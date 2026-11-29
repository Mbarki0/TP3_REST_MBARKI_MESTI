package fr.umontpellier.hai704i.agence.domaine;

import java.math.BigDecimal;

/**
 * Une offre telle que l'agence la publie : identifiant composite, prix avec marge.
 */
public record OffreAgence(IdentifiantComposite id, String hotelId, String hotelNom, String ville, int etoiles,
                          String chambre, int capacite, BigDecimal prixParNuit, BigDecimal prixTotal) {

    /**
     * @param hotelId l'identifiant de l'hôtel dans la configuration de l'agence : c'est lui
     *                qui préfixe, et non l'identifiant que l'hôtel se donne, pour garantir
     *                l'unicité dans l'agence et retrouver le fournisseur au retour
     */
    static OffreAgence depuis(String hotelId, OffreHotel offre, Marge marge) {
        return new OffreAgence(new IdentifiantComposite(hotelId, offre.offreId()), hotelId,
                offre.hotelNom(), offre.ville(), offre.etoiles(), offre.chambre(), offre.capacite(),
                marge.appliquer(offre.prixParNuit()), marge.appliquer(offre.prixTotal()));
    }
}
