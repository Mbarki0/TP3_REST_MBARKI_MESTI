package fr.umontpellier.hai704i.agence.domaine;

import fr.umontpellier.hai704i.agence.domaine.Reservations.CreationHotel;
import fr.umontpellier.hai704i.agence.domaine.Reservations.DemandeHotel;
import fr.umontpellier.hai704i.agence.domaine.Reservations.Modification;
import fr.umontpellier.hai704i.agence.domaine.Reservations.Photo;
import fr.umontpellier.hai704i.agence.domaine.Reservations.ReservationHotel;

import java.util.List;
import java.util.Optional;

/**
 * Ce que le métier de l'agence attend d'un hôtel, sans rien savoir de HTTP.
 *
 * <p>La réalisation HTTP est {@code client.ClientHotel}. Les tests du métier
 * utilisent des réalisations factices : c'est ce qui permet de tester la
 * composition et les pannes partielles sans réseau.
 *
 * <p>Contrat des échecs, commun à toutes les méthodes :
 * <ul>
 *   <li>{@link FournisseurIndisponible} : l'hôtel n'a pas rendu de décision ;</li>
 *   <li>{@link RefusMetier} : l'hôtel a répondu, et refuse.</li>
 * </ul>
 */
public interface FournisseurHotel {

    /** L'identifiant de l'hôtel dans la configuration de l'agence (préfixe des identifiants). */
    String id();

    /** Toutes les offres correspondant aux critères (toutes pages lues). */
    List<OffreHotel> rechercher(CriteresRecherche criteres);

    /** @return l'offre, ou vide si l'hôtel ne la connaît pas */
    Optional<OffreHotel> consulter(String offreId);

    /** @return la photo, ou vide si l'offre est inconnue */
    Optional<Photo> photo(String offreId);

    /** Crée (ou rejoue) une réservation ; la clé d'idempotence est transmise telle quelle. */
    CreationHotel reserver(DemandeHotel demande, String cleIdempotence);

    ReservationHotel consulterReservation(String reference);

    ReservationHotel modifierReservation(String reference, Modification modification, String versionAttendue);

    void annulerReservation(String reference);
}
