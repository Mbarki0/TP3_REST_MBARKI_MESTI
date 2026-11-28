package fr.umontpellier.hai704i.hotel.domaine;

import java.math.BigDecimal;
import java.util.Objects;

public record Offre(String id, String chambre, int capacite, BigDecimal prixParNuit) {

    public Offre {
        Objects.requireNonNull(id, "L'identifiant de l'offre est obligatoire");
        Objects.requireNonNull(chambre, "Le nom de la chambre est obligatoire");
        Objects.requireNonNull(prixParNuit, "Le prix par nuit est obligatoire");
        if (id.isBlank() || chambre.isBlank()) {
            throw new IllegalArgumentException("L'identifiant et le nom de la chambre doivent être renseignés");
        }
        if (capacite < 1) {
            throw new IllegalArgumentException("La capacité doit être positive");
        }
        if (prixParNuit.signum() < 0) {
            throw new IllegalArgumentException("Le prix par nuit ne peut pas être négatif");
        }
    }
}
