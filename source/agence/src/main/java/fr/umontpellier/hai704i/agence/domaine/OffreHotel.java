package fr.umontpellier.hai704i.agence.domaine;

import java.math.BigDecimal;

/**
 * Une offre telle que l'hôtel l'a décrite, AVANT la marge.
 *
 * <p>Ce type ne sort jamais de l'agence : le prix de base n'apparaît dans
 * aucune représentation publiée.
 *
 * @param prixTotal prix du séjour, présent seulement pour une recherche datée
 */
public record OffreHotel(String hotelId, String offreId, String hotelNom, String ville, int etoiles,
                         String chambre, int capacite, BigDecimal prixParNuit, BigDecimal prixTotal) {
}
