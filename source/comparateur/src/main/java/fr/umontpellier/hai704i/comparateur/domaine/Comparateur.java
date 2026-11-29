package fr.umontpellier.hai704i.comparateur.domaine;

import fr.umontpellier.hai704i.comparateur.domaine.Echecs.Indisponibilite;
import fr.umontpellier.hai704i.comparateur.domaine.Echecs.Refus;
import fr.umontpellier.hai704i.comparateur.domaine.Modele.Criteres;
import fr.umontpellier.hai704i.comparateur.domaine.Modele.DemandeReservation;
import fr.umontpellier.hai704i.comparateur.domaine.Modele.Incident;
import fr.umontpellier.hai704i.comparateur.domaine.Modele.Offre;
import fr.umontpellier.hai704i.comparateur.domaine.Modele.Reservation;
import fr.umontpellier.hai704i.comparateur.domaine.Modele.ReservationObtenue;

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
 * Le métier du comparateur : interroger plusieurs agences, agréger, classer, et
 * survivre à une agence absente — exactement comme l'agence survit à un hôtel absent.
 *
 * <p>Aucune dépendance à Spring ni à HTTP.
 */
public final class Comparateur {

    /** Classement : prix du séjour croissant, puis prix par nuit, puis agence et identifiant. */
    static final Comparator<Offre> ORDRE = Comparator
            .comparing(Offre::prixTotal, Comparator.nullsLast(Comparator.<BigDecimal>naturalOrder()))
            .thenComparing(Offre::prixParNuit, Comparator.nullsLast(Comparator.<BigDecimal>naturalOrder()))
            .thenComparing(Offre::agence)
            .thenComparing(Offre::id);

    private final Map<String, Agence> agences = new LinkedHashMap<>();
    private final Executor executeur;

    public Comparateur(List<Agence> agences, Executor executeur) {
        for (Agence agence : agences) {
            if (this.agences.putIfAbsent(agence.id(), agence) != null) {
                throw new IllegalArgumentException("Agence configurée deux fois : " + agence.id());
            }
        }
        this.executeur = executeur;
    }

    public List<String> agences() {
        return List.copyOf(agences.keySet());
    }

    /**
     * @param offres          toutes les offres obtenues, classées
     * @param incidents       ce qui a échoué : agences absentes, et hôtels absents signalés par les agences
     * @param agencesRepondues nombre d'agences ayant rendu une réponse exploitable
     */
    public record Resultat(List<Offre> offres, List<Incident> incidents, int agencesRepondues, int agencesInterrogees) {

        public boolean aucuneReponse() {
            return agencesInterrogees > 0 && agencesRepondues == 0;
        }
    }

    public Resultat rechercher(Criteres criteres) {
        var appels = agences.values().stream()
                .map(agence -> CompletableFuture.supplyAsync(() -> interroger(agence, criteres), executeur))
                .toList();
        List<Offre> offres = new ArrayList<>();
        List<Incident> incidents = new ArrayList<>();
        int reponses = 0;
        for (var appel : appels) {
            Reponse reponse = appel.join();
            incidents.addAll(reponse.incidents());
            if (reponse.repondu()) {
                reponses++;
                offres.addAll(reponse.offres());
            }
        }
        offres.sort(ORDRE);
        return new Resultat(List.copyOf(offres), List.copyOf(incidents), reponses, agences.size());
    }

    private record Reponse(boolean repondu, List<Offre> offres, List<Incident> incidents) {
    }

    /** Une agence, une réponse : son échec devient un incident nommé, sans emporter les autres. */
    private static Reponse interroger(Agence agence, Criteres criteres) {
        try {
            Agence.Recherche recherche = agence.rechercher(criteres);
            return new Reponse(true, recherche.offres(), recherche.incidentsHotels());
        } catch (Indisponibilite e) {
            List<Incident> incidents = new ArrayList<>();
            incidents.add(new Incident(agence.id(), null, e.cause().name(), e.getMessage()));
            incidents.addAll(e.details());
            return new Reponse(false, List.of(), incidents);
        } catch (Refus e) {
            return new Reponse(false, List.of(), List.of(new Incident(agence.id(), null, "REFUS", e.getMessage())));
        } catch (RuntimeException e) {
            return new Reponse(false, List.of(),
                    List.of(new Incident(agence.id(), null, "REPONSE_INVALIDE", String.valueOf(e.getMessage()))));
        }
    }

    public Optional<Offre> consulter(Offre offre) {
        return agence(offre.agence()).consulter(offre.id());
    }

    /** Réserve auprès de l'agence qui a publié l'offre, avec la clé choisie pour cette intention. */
    public ReservationObtenue reserver(IntentionsReservation.Intention intention, String cle) {
        return agence(intention.agence()).reserver(new DemandeReservation(intention.offreId(), intention.arrivee(),
                intention.depart(), intention.personnes(), intention.nom(), intention.prenom()), cle);
    }

    public Reservation retrouver(ReferenceComparateur reference) {
        return agence(reference.agence()).consulterReservation(reference.reference());
    }

    public Reservation modifierPersonnes(Reservation lue, int personnes) {
        return agence(lue.agence()).modifierPersonnes(lue.reference(), personnes, lue.version());
    }

    public void annuler(ReferenceComparateur reference) {
        agence(reference.agence()).annuler(reference.reference());
    }

    private Agence agence(String id) {
        Agence agence = agences.get(id);
        if (agence == null) {
            throw new Refus(Echecs.Motif.RESERVATION_INCONNUE, "Agence inconnue du comparateur : « " + id + " ».");
        }
        return agence;
    }
}
