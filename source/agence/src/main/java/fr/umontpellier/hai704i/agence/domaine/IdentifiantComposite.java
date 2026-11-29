package fr.umontpellier.hai704i.agence.domaine;

import java.util.Optional;

/**
 * Identifiant publié par l'agence : {@code <hotel>:<identifiant local>}.
 *
 * <p>Deux hôtels emploient les mêmes identifiants d'offre (« 7 » existe chez
 * Peyrou comme chez Saint-Roch) et les mêmes formes de référence. Préfixer par
 * l'identifiant de l'hôtel, tel que l'agence l'a configuré, rend l'identifiant
 * non ambigu dans l'API de l'agence et permet de retrouver le fournisseur à
 * qui transmettre la demande, sans rien stocker.
 *
 * <p>Le séparateur est le premier « : ». L'identifiant d'hôtel ne peut donc pas
 * en contenir ; la partie locale, elle, est transmise telle quelle.
 */
public record IdentifiantComposite(String hotel, String local) {

    public static final char SEPARATEUR = ':';

    public IdentifiantComposite {
        if (hotel == null || hotel.isBlank() || hotel.indexOf(SEPARATEUR) >= 0) {
            throw new IllegalArgumentException("Identifiant d'hôtel invalide : " + hotel);
        }
        if (local == null || local.isBlank()) {
            throw new IllegalArgumentException("Identifiant local vide.");
        }
    }

    /** @return l'identifiant décomposé, ou vide s'il n'a pas la forme attendue */
    public static Optional<IdentifiantComposite> lire(String texte) {
        if (texte == null) {
            return Optional.empty();
        }
        int position = texte.indexOf(SEPARATEUR);
        if (position <= 0 || position == texte.length() - 1) {
            return Optional.empty();
        }
        try {
            return Optional.of(new IdentifiantComposite(texte.substring(0, position), texte.substring(position + 1)));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    @Override
    public String toString() {
        return hotel + SEPARATEUR + local;
    }
}
