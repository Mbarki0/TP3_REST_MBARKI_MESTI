package fr.umontpellier.hai704i.agence.domaine;

/**
 * Pourquoi un fournisseur n'a pas rendu de réponse exploitable.
 *
 * <p>Trois situations que le sujet demande de distinguer :
 * <ul>
 *   <li>{@link #INJOIGNABLE} : personne n'écoute (connexion refusée, hôte inconnu) ;</li>
 *   <li>{@link #DELAI_CONNEXION} / {@link #DELAI_LECTURE} : le fournisseur est
 *       peut-être vivant, mais il n'a pas répondu dans le délai fixé ;</li>
 *   <li>{@link #ERREUR_FOURNISSEUR} : il a répondu, avec un 5xx — la faute est
 *       chez lui, pas chez l'agence.</li>
 * </ul>
 * {@link #REPONSE_INVALIDE} couvre une réponse reçue mais inutilisable (corps
 * illisible, statut inattendu).
 */
public enum CauseIncident {
    INJOIGNABLE,
    DELAI_CONNEXION,
    DELAI_LECTURE,
    ERREUR_FOURNISSEUR,
    REPONSE_INVALIDE;

    public boolean estUnDelai() {
        return this == DELAI_CONNEXION || this == DELAI_LECTURE;
    }
}
