package fr.umontpellier.hai704i.agence.domaine;

import fr.umontpellier.hai704i.agence.domaine.Reservations.Creation;
import fr.umontpellier.hai704i.agence.domaine.Reservations.CreationHotel;
import fr.umontpellier.hai704i.agence.domaine.Reservations.Demande;
import fr.umontpellier.hai704i.agence.domaine.Reservations.DemandeHotel;
import fr.umontpellier.hai704i.agence.domaine.Reservations.Modification;
import fr.umontpellier.hai704i.agence.domaine.Reservations.Photo;
import fr.umontpellier.hai704i.agence.domaine.Reservations.ReservationAgence;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

/**
 * Le métier de l'agence : composer plusieurs hôtels, appliquer la marge,
 * survivre aux pannes partielles.
 *
 * <p>Cette classe n'importe rien de Spring, et en particulier rien de Spring Web :
 * elle ne connaît ni URI, ni code de statut, ni en-tête. Elle ne parle aux hôtels
 * qu'à travers {@link FournisseurHotel}.
 */
public final class ServiceAgence {

    /** Tri publié : prix du séjour croissant, puis prix par nuit, puis identifiant (ordre stable). */
    static final Comparator<OffreAgence> ORDRE = Comparator
            .comparing(OffreAgence::prixTotal, Comparator.nullsLast(Comparator.<BigDecimal>naturalOrder()))
            .thenComparing(OffreAgence::prixParNuit, Comparator.nullsLast(Comparator.<BigDecimal>naturalOrder()))
            .thenComparing(offre -> offre.id().toString());

    private final Map<String, FournisseurHotel> fournisseurs = new LinkedHashMap<>();
    private final Marge marge;
    private final Executor executeur;

    /**
     * @param executeur où lancer les appels aux hôtels. En production, un groupe de
     *                  fils : les hôtels sont interrogés EN PARALLÈLE, la recherche dure
     *                  donc le temps du plus lent (borné par son délai), et non la somme.
     *                  Dans les tests, {@code Runnable::run} rend l'exécution séquentielle.
     */
    public ServiceAgence(List<FournisseurHotel> hotels, Marge marge, Executor executeur) {
        for (FournisseurHotel hotel : hotels) {
            if (fournisseurs.putIfAbsent(hotel.id(), hotel) != null) {
                throw new IllegalArgumentException("Hôtel configuré deux fois : " + hotel.id());
            }
        }
        this.marge = marge;
        this.executeur = executeur;
    }

    public List<String> hotels() {
        return List.copyOf(fournisseurs.keySet());
    }

    // ------------------------------------------------------------------ recherche

    public ResultatRecherche rechercher(CriteresRecherche criteres) {
        List<CompletableFuture<Reponse>> appels = fournisseurs.values().stream()
                .map(hotel -> CompletableFuture.supplyAsync(() -> interroger(hotel, criteres), executeur))
                .toList();

        List<OffreAgence> offres = new ArrayList<>();
        List<Incident> incidents = new ArrayList<>();
        int reponses = 0;
        for (CompletableFuture<Reponse> appel : appels) {
            Reponse reponse = appel.join();
            if (reponse.incident() != null) {
                incidents.add(reponse.incident());
            } else {
                // Un 200 avec une liste vide est une réponse : il compte comme un succès.
                reponses++;
                offres.addAll(reponse.offres());
            }
        }

        if (reponses == 0 && !fournisseurs.isEmpty()) {
            throw new RechercheImpossible(incidents);
        }
        offres.sort(ORDRE);
        return new ResultatRecherche(offres, incidents, fournisseurs.size());
    }

    /**
     * Un hôtel, une réponse. Le try/catch est DANS la boucle (ici, par hôtel) et non
     * autour : l'échec d'un hôtel devient un incident nommé, sans emporter les autres.
     */
    private Reponse interroger(FournisseurHotel hotel, CriteresRecherche criteres) {
        try {
            List<OffreAgence> offres = hotel.rechercher(criteres).stream()
                    .map(offre -> OffreAgence.depuis(hotel.id(), offre, marge))
                    .toList();
            return new Reponse(offres, null);
        } catch (FournisseurIndisponible e) {
            return new Reponse(List.of(), e.incident());
        } catch (RefusMetier e) {
            // Les critères ont été validés par l'agence : un refus ici est une réponse inattendue.
            return new Reponse(List.of(), new Incident(hotel.id(), CauseIncident.REPONSE_INVALIDE,
                    "l'hôtel a refusé la recherche : " + e.getMessage()));
        } catch (RuntimeException e) {
            return new Reponse(List.of(), new Incident(hotel.id(), CauseIncident.REPONSE_INVALIDE,
                    "réponse inexploitable : " + e.getMessage()));
        }
    }

    private record Reponse(List<OffreAgence> offres, Incident incident) {
    }

    // ------------------------------------------------------------------ offres

    /** @return l'offre avec la marge, ou vide si l'identifiant ne désigne aucune offre connue */
    public Optional<OffreAgence> consulterOffre(String identifiant) {
        return IdentifiantComposite.lire(identifiant).flatMap(id ->
                hotel(id.hotel()).flatMap(hotel -> hotel.consulter(id.local())
                        .map(offre -> OffreAgence.depuis(hotel.id(), offre, marge))));
    }

    public Optional<Photo> photo(String identifiant) {
        return IdentifiantComposite.lire(identifiant).flatMap(id ->
                hotel(id.hotel()).flatMap(hotel -> hotel.photo(id.local())));
    }

    // ------------------------------------------------------------------ réservations

    /**
     * Crée une réservation chez l'hôtel désigné par l'identifiant composite.
     *
     * <p>La clé d'idempotence reçue est transmise SANS modification : c'est ce qui
     * permet à un rejeu venu du comparateur d'être reconnu par l'hôtel. L'agence n'a
     * pas besoin de mémoriser les clés : l'hôtel le fait, et les persiste.
     */
    public Creation reserver(Demande demande, String cleIdempotence) {
        if (cleIdempotence == null || cleIdempotence.isBlank()) {
            throw new IllegalArgumentException("Une clé d'idempotence est obligatoire.");
        }
        IdentifiantComposite offre = IdentifiantComposite.lire(demande.offreId())
                .orElseThrow(() -> new RefusMetier(MotifRefus.OFFRE_INCONNUE,
                        "L'identifiant d'offre doit avoir la forme <hotel>:<offre>, par exemple peyrou:7."));
        FournisseurHotel hotel = hotel(offre.hotel())
                .orElseThrow(() -> new RefusMetier(MotifRefus.OFFRE_INCONNUE,
                        "Cette agence ne travaille pas avec l'hôtel « " + offre.hotel() + " »."));

        CreationHotel creation = hotel.reserver(new DemandeHotel(offre.local(), demande.arrivee(),
                demande.depart(), demande.personnes(), demande.nom(), demande.prenom()), cleIdempotence.strip());
        return new Creation(ReservationAgence.depuis(hotel.id(), creation.reservation(), marge), creation.rejeu());
    }

    public ReservationAgence consulterReservation(String reference) {
        var cible = reservation(reference);
        return ReservationAgence.depuis(cible.hotel().id(),
                cible.hotel().consulterReservation(cible.reference()), marge);
    }

    public ReservationAgence modifierReservation(String reference, Modification modification, String version) {
        var cible = reservation(reference);
        return ReservationAgence.depuis(cible.hotel().id(),
                cible.hotel().modifierReservation(cible.reference(), modification, version), marge);
    }

    public void annulerReservation(String reference) {
        var cible = reservation(reference);
        cible.hotel().annulerReservation(cible.reference());
    }

    private Cible reservation(String reference) {
        return IdentifiantComposite.lire(reference)
                .flatMap(id -> hotel(id.hotel()).map(hotel -> new Cible(hotel, id.local())))
                .orElseThrow(() -> new RefusMetier(MotifRefus.RESERVATION_INCONNUE,
                        "Référence inconnue de cette agence : " + reference));
    }

    private record Cible(FournisseurHotel hotel, String reference) {
    }

    private Optional<FournisseurHotel> hotel(String id) {
        return Optional.ofNullable(fournisseurs.get(id));
    }
}
