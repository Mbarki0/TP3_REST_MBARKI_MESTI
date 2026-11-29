package fr.umontpellier.hai704i.comparateur.console;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * Lecture validée des saisies : une valeur invalide est redemandée avec un message,
 * une ligne vide sur un champ obligatoire ramène au menu, la fin de l'entrée
 * (Ctrl+D, Ctrl+Z) termine proprement la session.
 */
final class Saisie {

    /** La fin de l'entrée standard : la console s'arrête proprement. */
    static final class FinDeSaisie extends RuntimeException {
    }

    /** L'utilisateur a laissé vide un champ obligatoire : retour au menu. */
    static final class Abandon extends RuntimeException {
    }

    private static final DateTimeFormatter FRANCAIS = DateTimeFormatter.ofPattern("dd/MM/uuuu");

    private final BufferedReader entree;
    private final PrintStream sortie;

    Saisie(BufferedReader entree, PrintStream sortie) {
        this.entree = entree;
        this.sortie = sortie;
    }

    String ligne(String invite) {
        sortie.print(invite);
        sortie.flush();
        try {
            String ligne = entree.readLine();
            if (ligne == null) {
                throw new FinDeSaisie();
            }
            return ligne.strip();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Vide → {@code defaut}. */
    String texte(String invite, String defaut) {
        String valeur = ligne(invite);
        return valeur.isEmpty() ? defaut : valeur;
    }

    /** Vide → retour au menu. */
    String obligatoire(String invite) {
        String valeur = ligne(invite);
        if (valeur.isEmpty()) {
            throw new Abandon();
        }
        return valeur;
    }

    /** AAAA-MM-JJ ou JJ/MM/AAAA ; redemandée tant qu'elle est illisible ; vide → retour au menu. */
    LocalDate date(String invite) {
        while (true) {
            String valeur = obligatoire(invite);
            try {
                return valeur.contains("/") ? LocalDate.parse(valeur, FRANCAIS) : LocalDate.parse(valeur);
            } catch (DateTimeParseException e) {
                sortie.println("  date illisible : utilisez AAAA-MM-JJ (ex. 2026-12-01) ou JJ/MM/AAAA");
            }
        }
    }

    /** Entier dans [min, max] ; vide → {@code defaut} s'il existe, sinon retour au menu. */
    int entier(String invite, int min, int max, Integer defaut) {
        while (true) {
            String valeur = ligne(invite);
            if (valeur.isEmpty()) {
                if (defaut != null) {
                    return defaut;
                }
                throw new Abandon();
            }
            try {
                int n = Integer.parseInt(valeur);
                if (n >= min && n <= max) {
                    return n;
                }
            } catch (NumberFormatException e) {
                // redemandé ci-dessous
            }
            sortie.println("  attendu : un nombre entre " + min + " et " + max);
        }
    }

    boolean oui(String invite) {
        String valeur = ligne(invite).toLowerCase();
        return valeur.equals("o") || valeur.equals("oui") || valeur.equals("y");
    }
}
