package fr.umontpellier.hai704i.hotel.domaine;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class CatalogueOffres {

    private final String ville;
    private final List<Offre> offres;

    public CatalogueOffres(String ville, List<Offre> offres) {
        this.ville = Objects.requireNonNull(ville, "La ville de l'hôtel est obligatoire");
        this.offres = List.copyOf(offres);
    }

    public List<Offre> rechercher(RechercheOffres recherche) {
        if (recherche.ville() != null && !ville.equalsIgnoreCase(recherche.ville())) {
            return List.of();
        }
        return offres.stream()
                .filter(offre -> recherche.personnes() == null || offre.capacite() >= recherche.personnes())
                .toList();
    }

    public Optional<Offre> trouver(String id) {
        return offres.stream().filter(offre -> offre.id().equals(id)).findFirst();
    }
}
