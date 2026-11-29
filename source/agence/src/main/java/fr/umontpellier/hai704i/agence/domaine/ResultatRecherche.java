package fr.umontpellier.hai704i.agence.domaine;

import java.util.List;

/**
 * Le résultat d'une recherche multi-hôtels : les offres obtenues ET la liste
 * nommée de ce qui a échoué.
 *
 * <p>Une liste silencieusement incomplète ne dirait pas ce qui s'est passé :
 * les incidents font partie du résultat, au même titre que les offres.
 */
public record ResultatRecherche(List<OffreAgence> offres, List<Incident> incidents, int fournisseursInterroges) {

    public ResultatRecherche {
        offres = List.copyOf(offres);
        incidents = List.copyOf(incidents);
    }

    public boolean estPartiel() {
        return !incidents.isEmpty();
    }
}
