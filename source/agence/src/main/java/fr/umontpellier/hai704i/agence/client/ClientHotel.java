package fr.umontpellier.hai704i.agence.client;

import fr.umontpellier.hai704i.agence.client.dto.HotelDto;
import fr.umontpellier.hai704i.agence.domaine.CauseIncident;
import fr.umontpellier.hai704i.agence.domaine.CriteresRecherche;
import fr.umontpellier.hai704i.agence.domaine.FournisseurHotel;
import fr.umontpellier.hai704i.agence.domaine.FournisseurIndisponible;
import fr.umontpellier.hai704i.agence.domaine.Incident;
import fr.umontpellier.hai704i.agence.domaine.MotifRefus;
import fr.umontpellier.hai704i.agence.domaine.OffreHotel;
import fr.umontpellier.hai704i.agence.domaine.RefusMetier;
import fr.umontpellier.hai704i.agence.domaine.Reservations.CreationHotel;
import fr.umontpellier.hai704i.agence.domaine.Reservations.DemandeHotel;
import fr.umontpellier.hai704i.agence.domaine.Reservations.Modification;
import fr.umontpellier.hai704i.agence.domaine.Reservations.Photo;
import fr.umontpellier.hai704i.agence.domaine.Reservations.ReservationHotel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.math.BigDecimal;
import java.net.ConnectException;
import java.net.NoRouteToHostException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Le client HTTP d'UN hôtel. Une instance par hôtel configuré.
 *
 * <p>C'est la seule classe de l'agence qui connaît l'API de l'hôtel : ses URI,
 * ses codes de statut, ses en-têtes, ses types de problème. Elle traduit tout
 * cela dans le vocabulaire du métier ({@link FournisseurHotel}) :
 * <ul>
 *   <li>l'hôtel a RÉPONDU 4xx → {@link RefusMetier}, avec un motif nommé ;</li>
 *   <li>l'hôtel a répondu 5xx, n'a pas répondu, ou trop tard →
 *       {@link FournisseurIndisponible}, avec une cause nommée.</li>
 * </ul>
 * Les codes ne sont pas « avalés » : ils sont convertis en un motif ou une cause
 * que l'appelant peut distinguer, et le détail de l'hôtel est conservé.
 */
public class ClientHotel implements FournisseurHotel {

    private static final Logger JOURNAL = LoggerFactory.getLogger(ClientHotel.class);
    private static final String OFFRES = "/api/v1/offres";
    private static final String RESERVATIONS = "/api/v1/reservations";
    private static final String TYPE_PROBLEME = "/probleme/";

    private final String id;
    private final String base;
    private final RestClient client;
    private final String autorisation;
    private final int taillePage;
    private final int pagesMax;

    /**
     * @param builder  injecté par Spring dans la configuration ; cloné ici, pour que les
     *                 réglages de cet hôtel (adresse, délais) ne fuient pas vers les autres
     * @param secret   le secret de l'agence pour cet hôtel ; il n'est ni journalisé, ni publié
     */
    public ClientHotel(String id, String base, String secret, RestClient.Builder builder,
                       Duration delaiConnexion, Duration delaiLecture, int taillePage, int pagesMax) {
        this.id = id;
        this.base = base;
        this.autorisation = "Bearer " + secret;
        this.taillePage = taillePage;
        this.pagesMax = pagesMax;
        // Spring Boot 4 : les réglages de délai vivent dans HttpClientSettings.
        // Sans délai explicite, un hôtel qui accepte la connexion sans jamais répondre
        // bloquerait l'agence indéfiniment.
        this.client = builder.clone()
                .baseUrl(base)
                .requestFactory(ClientHttpRequestFactoryBuilder.detect()
                        .build(HttpClientSettings.defaults().withTimeouts(delaiConnexion, delaiLecture)))
                .build();
    }

    @Override
    public String id() {
        return id;
    }

    // ------------------------------------------------------------------ offres

    /**
     * Lit TOUTES les pages utiles avant de rendre : l'agence agrège et trie
     * l'ensemble des offres, elle ne peut donc pas s'arrêter à la première page.
     * Le nombre de pages lues est borné ({@code pagesMax}) pour que la durée
     * d'une recherche reste bornée elle aussi.
     */
    @Override
    public List<OffreHotel> rechercher(CriteresRecherche criteres) {
        List<OffreHotel> offres = new ArrayList<>();
        for (int page = 0; page < pagesMax; page++) {
            int numero = page;
            ResponseEntity<HotelDto.Page> reponse = appeler(Contexte.OFFRE, () -> client.get()
                    .uri(uri -> uri.path(OFFRES)
                            .queryParamIfPresent("ville", Optional.ofNullable(criteres.ville()))
                            .queryParamIfPresent("arrivee", Optional.ofNullable(criteres.arrivee()))
                            .queryParamIfPresent("depart", Optional.ofNullable(criteres.depart()))
                            .queryParamIfPresent("personnes", Optional.ofNullable(criteres.personnes()))
                            .queryParam("page", numero)
                            .queryParam("taille", taillePage)
                            .build())
                    .accept(MediaType.APPLICATION_JSON)
                    .retrieve()
                    .toEntity(HotelDto.Page.class));
            HotelDto.Page corps = exiger(reponse.getBody(), "page d'offres");
            if (corps.elements() == null) {
                throw invalide("l'enveloppe ne contient pas « elements »");
            }
            corps.elements().forEach(offre -> offres.add(offre(offre)));
            if ((long) (page + 1) * taillePage >= corps.total() || corps.elements().isEmpty()) {
                return offres;
            }
        }
        JOURNAL.warn("Hôtel {} : lecture arrêtée après {} pages de {} offres", id, pagesMax, taillePage);
        return offres;
    }

    @Override
    public Optional<OffreHotel> consulter(String offreId) {
        try {
            ResponseEntity<HotelDto.Offre> reponse = appeler(Contexte.OFFRE, () -> client.get()
                    .uri(OFFRES + "/{id}", offreId)
                    .accept(MediaType.APPLICATION_JSON)
                    .retrieve()
                    .toEntity(HotelDto.Offre.class));
            return Optional.of(offre(exiger(reponse.getBody(), "offre")));
        } catch (RefusMetier e) {
            if (e.motif() == MotifRefus.OFFRE_INCONNUE) {
                return Optional.empty(); // un 404 est une réponse : « cette offre n'existe pas »
            }
            throw e;
        }
    }

    @Override
    public Optional<Photo> photo(String offreId) {
        try {
            ResponseEntity<byte[]> reponse = appeler(Contexte.OFFRE, () -> client.get()
                    .uri(OFFRES + "/{id}/photo", offreId)
                    .accept(MediaType.IMAGE_JPEG)
                    .retrieve()
                    .toEntity(byte[].class));
            MediaType type = reponse.getHeaders().getContentType();
            return Optional.of(new Photo(exiger(reponse.getBody(), "photo"),
                    type == null ? MediaType.IMAGE_JPEG_VALUE : type.toString(),
                    reponse.getHeaders().getETag()));
        } catch (RefusMetier e) {
            if (e.motif() == MotifRefus.OFFRE_INCONNUE) {
                return Optional.empty();
            }
            throw e;
        }
    }

    // ------------------------------------------------------------------ réservations

    /**
     * Crée une réservation, en lisant explicitement ce que le protocole dit :
     * le statut (201 création, 200 rejeu), {@code Idempotent-Replay}, {@code Location}
     * et {@code ETag}. La clé d'idempotence reçue est transmise telle quelle.
     */
    @Override
    public CreationHotel reserver(DemandeHotel demande, String cleIdempotence) {
        var corps = new HotelDto.DemandeReservation(demande.offreId(), demande.arrivee().toString(),
                demande.depart().toString(), demande.personnes(),
                new HotelDto.Personne(demande.nom(), demande.prenom()));
        ResponseEntity<HotelDto.Reservation> reponse = appeler(Contexte.CREATION, () -> client.post()
                .uri(RESERVATIONS)
                .header(HttpHeaders.AUTHORIZATION, autorisation)
                .header("Idempotency-Key", cleIdempotence)
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .body(corps)
                .retrieve()
                .toEntity(HotelDto.Reservation.class));

        int statut = reponse.getStatusCode().value();
        boolean rejeu = statut == 200 || "true".equalsIgnoreCase(reponse.getHeaders().getFirst("Idempotent-Replay"));
        if (statut != 200 && statut != 201) {
            throw invalide("statut inattendu à la création : " + statut);
        }
        String emplacement = reponse.getHeaders().getFirst(HttpHeaders.LOCATION);
        if (emplacement == null) {
            JOURNAL.warn("Hôtel {} : création sans en-tête Location", id);
        }
        JOURNAL.info("Hôtel {} : réservation {} ({}), Location={}", id,
                rejeu ? "rejouée" : "créée", statut, emplacement);
        return new CreationHotel(reservation(reponse), rejeu, emplacement);
    }

    @Override
    public ReservationHotel consulterReservation(String reference) {
        return reservation(appeler(Contexte.RESERVATION, () -> client.get()
                .uri(RESERVATIONS + "/{ref}", reference)
                .header(HttpHeaders.AUTHORIZATION, autorisation)
                .accept(MediaType.APPLICATION_JSON)
                .retrieve()
                .toEntity(HotelDto.Reservation.class)));
    }

    @Override
    public ReservationHotel modifierReservation(String reference, Modification modification, String version) {
        var corps = new HotelDto.Modification(modification.personnes(),
                modification.modifieClient() ? new HotelDto.Personne(modification.nom(), modification.prenom()) : null);
        return reservation(appeler(Contexte.RESERVATION, () -> client.patch()
                .uri(RESERVATIONS + "/{ref}", reference)
                .header(HttpHeaders.AUTHORIZATION, autorisation)
                .header(HttpHeaders.IF_MATCH, version)
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .body(corps)
                .retrieve()
                .toEntity(HotelDto.Reservation.class)));
    }

    @Override
    public void annulerReservation(String reference) {
        appeler(Contexte.RESERVATION, () -> client.delete()
                .uri(RESERVATIONS + "/{ref}", reference)
                .header(HttpHeaders.AUTHORIZATION, autorisation)
                .retrieve()
                .toBodilessEntity());
    }

    // ------------------------------------------------------------------ traduction

    /** Dans quel contexte un 404 a été reçu : il ne veut pas dire la même chose partout. */
    private enum Contexte { OFFRE, CREATION, RESERVATION }

    /**
     * Le SEUL endroit où les exceptions de Spring Web sont interceptées.
     * Au-delà de cette méthode, l'agence ne voit que des fautes de son métier.
     */
    private <T> T appeler(Contexte contexte, Supplier<T> appel) {
        try {
            return appel.get();
        } catch (RestClientResponseException e) {
            // L'hôtel a répondu : 4xx = décision de l'hôtel, 5xx = défaillance de l'hôtel.
            throw traduire(contexte, e);
        } catch (ResourceAccessException e) {
            // L'hôtel n'a pas répondu : aucune décision, seulement une panne.
            throw indisponible(e);
        } catch (RestClientException e) {
            // Réponse reçue mais inexploitable (corps illisible, type inattendu…).
            throw new FournisseurIndisponible(new Incident(id, CauseIncident.REPONSE_INVALIDE,
                    "réponse illisible : " + e.getMostSpecificCause().getMessage()), e);
        }
    }

    private RuntimeException traduire(Contexte contexte, RestClientResponseException e) {
        int statut = e.getStatusCode().value();
        Probleme probleme = probleme(e);
        if (statut >= 500) {
            return new FournisseurIndisponible(new Incident(id, CauseIncident.ERREUR_FOURNISSEUR,
                    "l'hôtel a répondu " + statut + " (" + probleme.detail() + ")"), e);
        }
        MotifRefus motif = switch (statut) {
            case 401 -> MotifRefus.AGENCE_NON_AUTORISEE;
            // 403 : la réservation existe mais appartient à une autre agence. Vue de cette
            // agence, elle n'existe pas : on ne révèle pas l'existence d'une réservation tierce.
            case 403 -> MotifRefus.RESERVATION_INCONNUE;
            case 404 -> contexte == Contexte.OFFRE ? MotifRefus.OFFRE_INCONNUE : MotifRefus.RESERVATION_INCONNUE;
            case 409 -> probleme.estDeType("reservation-annulee") ? MotifRefus.RESERVATION_ANNULEE
                    : MotifRefus.OFFRE_DEJA_PRISE;
            case 412 -> MotifRefus.VERSION_PERIMEE;
            case 422 -> probleme.estDeType("cle-idempotence-reutilisee") ? MotifRefus.CLE_REUTILISEE
                    : probleme.estDeType("offre-inconnue") ? MotifRefus.OFFRE_INCONNUE
                    : MotifRefus.DEMANDE_INVALIDE;
            case 400, 428 -> MotifRefus.DEMANDE_INVALIDE;
            default -> null;
        };
        if (motif == null) {
            return new FournisseurIndisponible(new Incident(id, CauseIncident.REPONSE_INVALIDE,
                    "statut inattendu " + statut + " (" + probleme.detail() + ")"), e);
        }
        String detail = switch (statut) {
            case 401 -> "l'hôtel « " + id + " » a refusé les identifiants de l'agence (401)";
            case 403 -> "Réservation inconnue de cette agence."; // le détail de l'hôtel révélerait son existence
            default -> probleme.detail();
        };
        return new RefusMetier(motif, detail);
    }

    /**
     * Sépare le délai dépassé de la connexion impossible. Les deux arrivent par la même
     * porte ({@link ResourceAccessException}) ; seule la cause les distingue, et sa classe
     * dépend de la pile HTTP réellement utilisée. On parcourt donc toute la chaîne des causes.
     */
    private FournisseurIndisponible indisponible(ResourceAccessException e) {
        CauseIncident cause;
        String detail;
        if (contient(e, HttpConnectTimeoutException.class)
                || (contient(e, SocketTimeoutException.class) && message(e).toLowerCase().contains("connect"))) {
            cause = CauseIncident.DELAI_CONNEXION;
            detail = "pas de connexion dans le délai fixé";
        } else if (contient(e, HttpTimeoutException.class) || contient(e, SocketTimeoutException.class)) {
            cause = CauseIncident.DELAI_LECTURE;
            detail = "connecté, mais pas de réponse dans le délai fixé";
        } else if (contient(e, ConnectException.class) || contient(e, UnknownHostException.class)
                || contient(e, NoRouteToHostException.class)) {
            cause = CauseIncident.INJOIGNABLE;
            detail = "connexion impossible à " + base;
        } else {
            cause = CauseIncident.INJOIGNABLE;
            detail = "échange interrompu (" + message(e) + ")";
        }
        JOURNAL.warn("Hôtel {} indisponible : {} — {}", id, cause, detail);
        return new FournisseurIndisponible(new Incident(id, cause, detail), e);
    }

    private static boolean contient(Throwable erreur, Class<? extends Throwable> type) {
        for (Throwable t = erreur; t != null; t = t.getCause()) {
            if (type.isInstance(t)) {
                return true;
            }
            if (t.getCause() == t) {
                break;
            }
        }
        return false;
    }

    /** Certaines causes (une connexion refusée) n'ont pas de message : on retombe sur leur nom. */
    private static String message(ResourceAccessException e) {
        Throwable racine = e.getMostSpecificCause();
        String message = racine.getMessage();
        return message == null || message.isBlank() ? racine.getClass().getSimpleName() : message;
    }

    /** Le corps problem+json de l'hôtel, s'il est lisible. */
    private static Probleme probleme(RestClientResponseException e) {
        try {
            ProblemDetail p = e.getResponseBodyAs(ProblemDetail.class);
            if (p != null) {
                String detail = p.getDetail() != null ? p.getDetail()
                        : p.getTitle() != null ? p.getTitle() : e.getStatusText();
                return new Probleme(p.getType() == null ? "" : p.getType().toString(), detail);
            }
        } catch (RuntimeException illisible) {
            // Corps absent ou non JSON : on garde au moins le statut.
        }
        return new Probleme("", e.getStatusCode().value() + " " + e.getStatusText());
    }

    private record Probleme(String type, String detail) {
        boolean estDeType(String nom) {
            return type.endsWith(TYPE_PROBLEME + nom);
        }
    }

    // ------------------------------------------------------------------ conversion

    private OffreHotel offre(HotelDto.Offre o) {
        if (o.id() == null || o.hotel() == null || o.prixParNuit() == null) {
            throw invalide("offre incomplète");
        }
        return new OffreHotel(id, o.id(), o.hotel().nom(), o.hotel().ville(), o.hotel().etoiles(),
                o.chambre(), o.capacite(), montant(o.prixParNuit()),
                o.prixTotal() == null ? null : montant(o.prixTotal()));
    }

    private ReservationHotel reservation(ResponseEntity<HotelDto.Reservation> reponse) {
        HotelDto.Reservation r = exiger(reponse.getBody(), "réservation");
        try {
            return new ReservationHotel(r.reference(), r.statut(), r.offreId(), LocalDate.parse(r.arrivee()),
                    LocalDate.parse(r.depart()), r.personnes(),
                    r.client() == null ? null : r.client().nom(),
                    r.client() == null ? null : r.client().prenom(),
                    montant(r.prixTotal()), reponse.getHeaders().getETag());
        } catch (RuntimeException e) {
            throw invalide("réservation illisible (" + e.getMessage() + ")");
        }
    }

    private BigDecimal montant(String texte) {
        try {
            return new BigDecimal(texte);
        } catch (RuntimeException e) {
            throw invalide("montant illisible : " + texte);
        }
    }

    private <T> T exiger(T corps, String quoi) {
        if (corps == null) {
            throw invalide(quoi + " sans corps");
        }
        return corps;
    }

    private FournisseurIndisponible invalide(String detail) {
        return new FournisseurIndisponible(new Incident(id, CauseIncident.REPONSE_INVALIDE, detail), null);
    }
}
