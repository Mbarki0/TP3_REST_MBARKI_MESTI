package fr.umontpellier.hai704i.agence.domaine;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * La marge de l'agence, en taux : {@code 0.10} pour 10 %.
 *
 * <p>Règle d'arrondi retenue : le prix agence vaut {@code prix hôtel × (1 + taux)},
 * arrondi au centime, demi vers le haut ({@link RoundingMode#HALF_UP}). La marge
 * s'applique à chaque montant reçu de l'hôtel (prix par nuit et prix du séjour),
 * et non au prix par nuit déjà arrondi multiplié par le nombre de nuits : le
 * total publié est donc toujours cohérent avec le total de l'hôtel.
 *
 * <p>{@code BigDecimal} et non {@code double} : 0.1 n'a pas de représentation
 * binaire exacte, et un prix doit se calculer en décimal.
 */
public final class Marge {

    private final BigDecimal taux;
    private final BigDecimal coefficient;

    public Marge(BigDecimal taux) {
        if (taux == null || taux.signum() < 0) {
            throw new IllegalArgumentException("La marge doit être un taux positif ou nul (0.10 pour 10 %).");
        }
        this.taux = taux;
        this.coefficient = BigDecimal.ONE.add(taux);
    }

    public BigDecimal appliquer(BigDecimal prixHotel) {
        if (prixHotel == null) {
            return null;
        }
        return prixHotel.multiply(coefficient).setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal taux() {
        return taux;
    }
}
