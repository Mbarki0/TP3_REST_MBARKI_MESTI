package fr.umontpellier.hai704i.agence.domaine;

/**
 * Les refus métier que l'agence sait nommer, qu'ils viennent d'elle ou d'un hôtel.
 */
public enum MotifRefus {
    /** L'offre visée n'existe pas (identifiant mal formé, hôtel ou offre inconnus). */
    OFFRE_INCONNUE,
    /** La chambre est déjà réservée sur tout ou partie du séjour. */
    OFFRE_DEJA_PRISE,
    /** La demande est lisible mais inacceptable (capacité, dates…). */
    DEMANDE_INVALIDE,
    /** La clé d'idempotence a déjà servi pour une autre demande. */
    CLE_REUTILISEE,
    /** Référence inconnue, ou appartenant à une autre agence. */
    RESERVATION_INCONNUE,
    /** La version fournie dans If-Match n'est plus la version courante. */
    VERSION_PERIMEE,
    /** La réservation est annulée et ne peut plus être modifiée. */
    RESERVATION_ANNULEE,
    /** L'hôtel a refusé le secret de l'agence : problème de configuration en amont. */
    AGENCE_NON_AUTORISEE
}
