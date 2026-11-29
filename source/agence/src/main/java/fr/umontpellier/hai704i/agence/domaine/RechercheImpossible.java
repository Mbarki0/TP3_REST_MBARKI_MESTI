package fr.umontpellier.hai704i.agence.domaine;

import java.util.List;

/**
 * Aucun hôtel n'a rendu de réponse exploitable : l'agence n'a rien à rendre,
 * et le problème est en amont.
 *
 * <p>Règle retenue : si TOUS les échecs sont des délais dépassés, l'agence
 * rendra {@code 504 Gateway Timeout} ; dans tous les autres cas d'échec total,
 * {@code 502 Bad Gateway}. Il suffit d'un hôtel qui répond, même avec une liste
 * vide, pour que la recherche soit un succès ({@code 200}).
 */
public class RechercheImpossible extends RuntimeException {

    private final transient List<Incident> incidents;

    public RechercheImpossible(List<Incident> incidents) {
        super("Aucun hôtel n'a pu répondre (" + incidents.size() + " incident(s)).");
        this.incidents = List.copyOf(incidents);
    }

    public List<Incident> incidents() {
        return incidents;
    }

    public boolean uniquementDesDelais() {
        return !incidents.isEmpty() && incidents.stream().allMatch(i -> i.cause().estUnDelai());
    }
}
