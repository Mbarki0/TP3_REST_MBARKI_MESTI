package fr.umontpellier.hai704i.hotel.domaine;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

public record RechercheOffres(String ville, LocalDate arrivee, LocalDate depart, Integer personnes) {

    public RechercheOffres {
        if ((arrivee == null) != (depart == null)) {
            throw new IllegalArgumentException("L'arrivée et le départ doivent être fournis ensemble");
        }
        if (arrivee != null && !arrivee.isBefore(depart)) {
            throw new IllegalArgumentException("Le départ doit être après l'arrivée");
        }
        if (personnes != null && personnes < 1) {
            throw new IllegalArgumentException("Le nombre de personnes doit être positif");
        }
    }

    public Optional<BigDecimal> prixTotal(Offre offre) {
        if (arrivee == null) {
            return Optional.empty();
        }
        long nuits = ChronoUnit.DAYS.between(arrivee, depart);
        return Optional.of(offre.prixParNuit().multiply(BigDecimal.valueOf(nuits)));
    }
}
