package fr.umontpellier.hai704i.agence.domaine;

/**
 * Le fournisseur n'a PAS rendu de décision : panne, délai, 5xx.
 *
 * <p>À ne pas confondre avec {@link RefusMetier}, où le fournisseur a bien
 * répondu, et refuse.
 */
public class FournisseurIndisponible extends RuntimeException {

    private final transient Incident incident;

    public FournisseurIndisponible(Incident incident, Throwable cause) {
        super("hôtel " + incident.fournisseur() + " : " + incident.detail(), cause);
        this.incident = incident;
    }

    public Incident incident() {
        return incident;
    }
}
