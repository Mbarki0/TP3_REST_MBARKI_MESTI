package fr.umontpellier.hai704i.comparateur.domaine;

import fr.umontpellier.hai704i.comparateur.domaine.Modele.Criteres;
import fr.umontpellier.hai704i.comparateur.domaine.Modele.DemandeReservation;
import fr.umontpellier.hai704i.comparateur.domaine.Modele.Incident;
import fr.umontpellier.hai704i.comparateur.domaine.Modele.Offre;
import fr.umontpellier.hai704i.comparateur.domaine.Modele.Reservation;
import fr.umontpellier.hai704i.comparateur.domaine.Modele.ReservationObtenue;

import java.util.List;
import java.util.Optional;

/**
 * Ce que le comparateur attend d'une agence, sans rien savoir de HTTP.
 * Réalisation HTTP : {@code client.ClientAgence} ; dans les tests, des agences factices.
 *
 * <p>Toutes les méthodes peuvent lever {@link Echecs.Refus} (décision négative)
 * ou {@link Echecs.Indisponibilite} (pas de décision).
 */
public interface Agence {

    String id();

    /** Les offres de l'agence et les incidents de SES hôtels (résultat partiel). */
    Recherche rechercher(Criteres criteres);

    Optional<Offre> consulter(String offreId);

    /** La clé d'idempotence est transmise à l'agence, qui la transmet à l'hôtel. */
    ReservationObtenue reserver(DemandeReservation demande, String cleIdempotence);

    Reservation consulterReservation(String reference);

    Reservation modifierPersonnes(String reference, int personnes, String version);

    void annuler(String reference);

    record Recherche(List<Offre> offres, List<Incident> incidentsHotels) {
        public Recherche {
            offres = List.copyOf(offres);
            incidentsHotels = List.copyOf(incidentsHotels);
        }
    }
}
