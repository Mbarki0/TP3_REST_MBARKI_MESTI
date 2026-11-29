package fr.umontpellier.hai704i.comparateur.client;

import fr.umontpellier.hai704i.comparateur.client.dto.AgenceDto;
import fr.umontpellier.hai704i.comparateur.domaine.Agence;
import fr.umontpellier.hai704i.comparateur.domaine.Echecs.Cause;
import fr.umontpellier.hai704i.comparateur.domaine.Echecs.Indisponibilite;
import fr.umontpellier.hai704i.comparateur.domaine.Echecs.Motif;
import fr.umontpellier.hai704i.comparateur.domaine.Echecs.Refus;
import fr.umontpellier.hai704i.comparateur.domaine.Modele.Criteres;
import fr.umontpellier.hai704i.comparateur.domaine.Modele.DemandeReservation;
import fr.umontpellier.hai704i.comparateur.domaine.Modele.Incident;
import fr.umontpellier.hai704i.comparateur.domaine.Modele.Offre;
import fr.umontpellier.hai704i.comparateur.domaine.Modele.Reservation;
import fr.umontpellier.hai704i.comparateur.domaine.Modele.ReservationObtenue;
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.math.BigDecimal;
import java.net.SocketTimeoutException;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Le client HTTP d'UNE agence. C'est ici, et seulement ici, que vivent les URI,
 * les codes de statut et les en-têtes : la console n'en connaît aucun.
 */
public class ClientAgence implements Agence {

    private static final String OFFRES = "/api/v1/offres";
    private static final String RESERVATIONS = "/api/v1/reservations";

    private final String id;
    private final RestClient client;

    /**
     * @param delaiLecture doit dépasser la durée maximale d'une recherche de l'agence
     *                     (ses propres délais vers les hôtels), sinon le comparateur
     *                     abandonnerait une agence qui allait répondre avec un résultat partiel
     */
    public ClientAgence(String id, String base, RestClient.Builder builder, Duration delaiConnexion,
                        Duration delaiLecture) {
        this.id = id;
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

    @Override
    public Recherche rechercher(Criteres criteres) {
        ResponseEntity<AgenceDto.Page> reponse = appeler(Contexte.OFFRE, () -> client.get()
                .uri(uri -> uri.path(OFFRES)
                        .queryParamIfPresent("ville", Optional.ofNullable(criteres.ville()))
                        .queryParam("arrivee", criteres.arrivee())
                        .queryParam("depart", criteres.depart())
                        .queryParam("personnes", criteres.personnes())
                        .build())
                .accept(MediaType.APPLICATION_JSON)
                .retrieve()
                .toEntity(AgenceDto.Page.class));
        AgenceDto.Page page = exiger(reponse.getBody());
        List<Offre> offres = page.elements() == null ? List.of()
                : page.elements().stream().map(this::offre).toList();
        List<Incident> incidents = page.incidents() == null ? List.of()
                : page.incidents().stream().map(this::incident).toList();
        return new Recherche(offres, incidents);
    }

    @Override
    public Optional<Offre> consulter(String offreId) {
        try {
            return Optional.of(offre(exiger(appeler(Contexte.OFFRE, () -> client.get()
                    .uri(OFFRES + "/{id}", offreId)
                    .accept(MediaType.APPLICATION_JSON)
                    .retrieve()
                    .toEntity(AgenceDto.Offre.class)).getBody())));
        } catch (Refus e) {
            if (e.motif() == Motif.OFFRE_INCONNUE) {
                return Optional.empty();
            }
            throw e;
        }
    }

    @Override
    public ReservationObtenue reserver(DemandeReservation d, String cle) {
        var corps = new AgenceDto.DemandeReservation(d.offreId(), d.arrivee().toString(), d.depart().toString(),
                d.personnes(), new AgenceDto.Personne(d.nom(), d.prenom()));
        ResponseEntity<AgenceDto.Reservation> reponse = appeler(Contexte.CREATION, () -> client.post()
                .uri(RESERVATIONS)
                .header("Idempotency-Key", cle)
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .body(corps)
                .retrieve()
                .toEntity(AgenceDto.Reservation.class));
        boolean rejeu = reponse.getStatusCode().value() == 200
                || "true".equalsIgnoreCase(reponse.getHeaders().getFirst("Idempotent-Replay"));
        return new ReservationObtenue(reservation(reponse), rejeu);
    }

    @Override
    public Reservation consulterReservation(String reference) {
        return reservation(appeler(Contexte.RESERVATION, () -> client.get()
                .uri(RESERVATIONS + "/{ref}", reference)
                .accept(MediaType.APPLICATION_JSON)
                .retrieve()
                .toEntity(AgenceDto.Reservation.class)));
    }

    @Override
    public Reservation modifierPersonnes(String reference, int personnes, String version) {
        return reservation(appeler(Contexte.RESERVATION, () -> client.patch()
                .uri(RESERVATIONS + "/{ref}", reference)
                .header(HttpHeaders.IF_MATCH, version)
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .body(new AgenceDto.Modification(personnes))
                .retrieve()
                .toEntity(AgenceDto.Reservation.class)));
    }

    @Override
    public void annuler(String reference) {
        appeler(Contexte.RESERVATION, () -> client.delete()
                .uri(RESERVATIONS + "/{ref}", reference)
                .retrieve()
                .toBodilessEntity());
    }

    // ------------------------------------------------------------------ traduction

    private enum Contexte { OFFRE, CREATION, RESERVATION }

    private <T> T appeler(Contexte contexte, Supplier<T> appel) {
        try {
            return appel.get();
        } catch (RestClientResponseException e) {
            throw traduire(contexte, e);
        } catch (ResourceAccessException e) {
            boolean delai = contient(e, HttpTimeoutException.class) || contient(e, SocketTimeoutException.class);
            throw new Indisponibilite(id, delai ? Cause.AGENCE_DELAI : Cause.AGENCE_INJOIGNABLE,
                    delai ? "l'agence n'a pas répondu dans le délai du comparateur" : "l'agence est injoignable",
                    List.of(), e);
        } catch (RestClientException e) {
            throw new Indisponibilite(id, Cause.REPONSE_INVALIDE, "réponse illisible de l'agence", List.of(), e);
        }
    }

    private RuntimeException traduire(Contexte contexte, RestClientResponseException e) {
        int statut = e.getStatusCode().value();
        AgenceDto.Probleme probleme = probleme(e);
        String detail = probleme.detail() != null ? probleme.detail()
                : probleme.title() != null ? probleme.title() : "statut " + statut;
        String type = probleme.type() == null ? "" : probleme.type();
        List<Incident> details = probleme.incidents() == null ? List.of()
                : probleme.incidents().stream().map(this::incident).toList();

        if (statut == 502 || statut == 504) {
            Cause cause = type.endsWith("agence-non-autorisee") ? Cause.AGENCE_NON_AUTORISEE
                    : statut == 504 ? Cause.HOTEL_DELAI : Cause.HOTEL_INDISPONIBLE;
            return new Indisponibilite(id, cause, detail, details, e);
        }
        if (statut >= 500) {
            return new Indisponibilite(id, Cause.AGENCE_ERREUR, "l'agence a répondu " + statut, List.of(), e);
        }
        Motif motif = switch (statut) {
            case 404 -> contexte == Contexte.OFFRE ? Motif.OFFRE_INCONNUE : Motif.RESERVATION_INCONNUE;
            case 409 -> type.endsWith("reservation-annulee") ? Motif.RESERVATION_ANNULEE : Motif.OFFRE_DEJA_PRISE;
            case 412 -> Motif.VERSION_PERIMEE;
            case 422 -> type.endsWith("cle-idempotence-reutilisee") ? Motif.CLE_REUTILISEE
                    : type.endsWith("offre-inconnue") ? Motif.OFFRE_INCONNUE : Motif.DEMANDE_INVALIDE;
            default -> Motif.DEMANDE_INVALIDE; // 400, 428 : demande mal formée
        };
        return new Refus(motif, detail);
    }

    private static AgenceDto.Probleme probleme(RestClientResponseException e) {
        try {
            AgenceDto.Probleme p = e.getResponseBodyAs(AgenceDto.Probleme.class);
            if (p != null) {
                return p;
            }
        } catch (RuntimeException illisible) {
            // pas de problem+json : on garde le statut
        }
        return new AgenceDto.Probleme(null, null, e.getStatusCode().value(), null, null);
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

    // ------------------------------------------------------------------ conversion

    private Offre offre(AgenceDto.Offre o) {
        var hotel = o.hotel() == null ? new AgenceDto.Hotel(null, "?", null, 0) : o.hotel();
        return new Offre(id, o.id(), hotel.id(), hotel.nom(), hotel.ville(), hotel.etoiles(), o.chambre(),
                o.capacite(), montant(o.prixParNuit()), montant(o.prixTotal()));
    }

    private Incident incident(AgenceDto.Incident i) {
        return new Incident(id, i.fournisseur(), i.cause(), i.detail());
    }

    private Reservation reservation(ResponseEntity<AgenceDto.Reservation> reponse) {
        AgenceDto.Reservation r = exiger(reponse.getBody());
        try {
            return new Reservation(id, r.reference(), r.statut(), r.offreId(), r.hotel(),
                    LocalDate.parse(r.arrivee()), LocalDate.parse(r.depart()), r.personnes(),
                    r.client() == null ? null : r.client().nom(), r.client() == null ? null : r.client().prenom(),
                    montant(r.prixTotal()), reponse.getHeaders().getETag());
        } catch (RuntimeException e) {
            throw new Indisponibilite(id, Cause.REPONSE_INVALIDE, "réservation illisible", List.of(), e);
        }
    }

    private static BigDecimal montant(String texte) {
        return texte == null ? null : new BigDecimal(texte);
    }

    private <T> T exiger(T corps) {
        if (corps == null) {
            throw new Indisponibilite(id, Cause.REPONSE_INVALIDE, "réponse sans corps", List.of(), null);
        }
        return corps;
    }
}
