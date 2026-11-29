package fr.umontpellier.hai704i.agence.domaine;

/**
 * Un échec nommé : quel fournisseur, quelle cause, et un détail lisible.
 */
public record Incident(String fournisseur, CauseIncident cause, String detail) {
}
