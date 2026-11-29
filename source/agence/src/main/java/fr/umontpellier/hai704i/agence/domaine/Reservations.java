package fr.umontpellier.hai704i.agence.domaine;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Les types de la réservation, côté agence.
 *
 * <p>L'agence ne stocke rien : la réservation vit chez l'hôtel, qui en est la
 * seule source de vérité (et qui la persiste en JPA/H2). L'agence relaie, ajoute
 * son secret, applique sa marge à la lecture et rend des identifiants composites.
 */
public final class Reservations {

    private Reservations() {
    }

    /** Ce que le client de l'agence demande, avec l'offre en identifiant composite. */
    public record Demande(String offreId, LocalDate arrivee, LocalDate depart, int personnes,
                          String nom, String prenom) {
    }

    /** Ce qui part vers l'hôtel : l'offre en identifiant LOCAL. */
    public record DemandeHotel(String offreId, LocalDate arrivee, LocalDate depart, int personnes,
                               String nom, String prenom) {
    }

    /** Modification partielle : un champ {@code null} reste inchangé. */
    public record Modification(Integer personnes, String nom, String prenom) {

        public boolean modifieClient() {
            return nom != null || prenom != null;
        }
    }

    /**
     * Une réservation telle que l'hôtel l'a rendue, prix de BASE.
     *
     * @param version jeton opaque de version (la valeur de l'ETag de l'hôtel)
     */
    public record ReservationHotel(String reference, String statut, String offreId, LocalDate arrivee,
                                   LocalDate depart, int personnes, String nom, String prenom,
                                   BigDecimal prixTotal, String version) {
    }

    /**
     * Le résultat d'une création chez l'hôtel.
     *
     * @param rejeu       vrai si l'hôtel a reconnu la clé et n'a rien créé (200 + Idempotent-Replay)
     * @param emplacement l'URI rendue par l'hôtel dans Location ; conservée pour la trace,
     *                    jamais publiée (l'agence publie ses propres URI)
     */
    public record CreationHotel(ReservationHotel reservation, boolean rejeu, String emplacement) {
    }

    /** Une réservation telle que l'agence la publie : référence composite, prix avec marge. */
    public record ReservationAgence(IdentifiantComposite reference, String statut, IdentifiantComposite offreId,
                                    LocalDate arrivee, LocalDate depart, int personnes, String nom,
                                    String prenom, BigDecimal prixTotal, String version) {

        static ReservationAgence depuis(String hotelId, ReservationHotel r, Marge marge) {
            return new ReservationAgence(new IdentifiantComposite(hotelId, r.reference()), r.statut(),
                    new IdentifiantComposite(hotelId, r.offreId()), r.arrivee(), r.depart(), r.personnes(),
                    r.nom(), r.prenom(), marge.appliquer(r.prixTotal()), r.version());
        }
    }

    /** Le résultat publié d'une création : la réservation, et s'il s'agissait d'un rejeu. */
    public record Creation(ReservationAgence reservation, boolean rejeu) {
    }

    /** Une photo relayée : octets, type de média et version, tels que l'hôtel les a rendus. */
    public record Photo(byte[] octets, String typeMedia, String version) {
    }
}
