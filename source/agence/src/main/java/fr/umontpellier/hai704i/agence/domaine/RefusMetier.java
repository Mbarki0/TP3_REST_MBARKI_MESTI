package fr.umontpellier.hai704i.agence.domaine;

/**
 * Une décision négative : la demande a été comprise, et refusée.
 */
public class RefusMetier extends RuntimeException {

    private final MotifRefus motif;

    public RefusMetier(MotifRefus motif, String detail) {
        super(detail);
        this.motif = motif;
    }

    public MotifRefus motif() {
        return motif;
    }
}
