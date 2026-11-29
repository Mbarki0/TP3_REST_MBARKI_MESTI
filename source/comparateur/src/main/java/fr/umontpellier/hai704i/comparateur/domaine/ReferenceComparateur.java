package fr.umontpellier.hai704i.comparateur.domaine;

import java.util.Optional;

/**
 * La référence donnée à l'utilisateur : {@code <agence>:<référence de l'agence>},
 * par exemple {@code atlas:peyrou:R-3f2c…}. Elle suffit pour retrouver la réservation,
 * y compris dans une autre session du comparateur, puisqu'elle dit à quelle agence
 * la demander.
 */
public record ReferenceComparateur(String agence, String reference) {

    public ReferenceComparateur {
        if (agence == null || agence.isBlank() || agence.indexOf(':') >= 0
                || reference == null || reference.isBlank()) {
            throw new IllegalArgumentException("Référence invalide.");
        }
    }

    public static Optional<ReferenceComparateur> lire(String texte) {
        if (texte == null) {
            return Optional.empty();
        }
        String nettoye = texte.strip();
        int position = nettoye.indexOf(':');
        if (position <= 0 || position == nettoye.length() - 1) {
            return Optional.empty();
        }
        try {
            return Optional.of(new ReferenceComparateur(nettoye.substring(0, position), nettoye.substring(position + 1)));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    @Override
    public String toString() {
        return agence + ":" + reference;
    }
}
