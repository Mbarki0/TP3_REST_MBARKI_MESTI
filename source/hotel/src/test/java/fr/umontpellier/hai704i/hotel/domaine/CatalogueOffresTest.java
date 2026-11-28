package fr.umontpellier.hai704i.hotel.domaine;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CatalogueOffresTest {

    private static final Offre SIMPLE = new Offre("1", "Simple", 1, new BigDecimal("90.00"));
    private static final Offre DOUBLE = new Offre("7", "Double", 2, new BigDecimal("120.00"));
    private static final LocalDate ARRIVEE = LocalDate.of(2026, 12, 1);
    private static final LocalDate DEPART = ARRIVEE.plusDays(2);

    private final CatalogueOffres catalogue = new CatalogueOffres("Montpellier", List.of(SIMPLE, DOUBLE));

    @Test
    void renvoieToutesLesOffresSansFiltre() {
        assertEquals(List.of(SIMPLE, DOUBLE), catalogue.rechercher(new RechercheOffres(null, null, null, null)));
    }

    @Test
    void filtreParVilleEtCapacite() {
        var recherche = new RechercheOffres("montpellier", ARRIVEE, DEPART, 2);
        assertEquals(List.of(DOUBLE), catalogue.rechercher(recherche));
        assertTrue(catalogue.rechercher(new RechercheOffres("Nîmes", ARRIVEE, DEPART, 2)).isEmpty());
        assertTrue(catalogue.rechercher(new RechercheOffres(null, null, null, 3)).isEmpty());
    }

    @Test
    void distingueUneOffreConnueDuneOffreAbsente() {
        assertEquals(DOUBLE, catalogue.trouver("7").orElseThrow());
        assertTrue(catalogue.trouver("9").isEmpty());
    }

    @Test
    void calculeLePrixDuSejourSeulementSiLesDatesSontFournies() {
        var rechercheDatee = new RechercheOffres(null, ARRIVEE, DEPART, null);
        assertEquals(new BigDecimal("240.00"), rechercheDatee.prixTotal(DOUBLE).orElseThrow());
        assertTrue(new RechercheOffres(null, null, null, null).prixTotal(DOUBLE).isEmpty());
    }

    @Test
    void rejetteLesCriteresIncoherents() {
        assertThrows(IllegalArgumentException.class, () -> new RechercheOffres(null, ARRIVEE, null, null));
        assertThrows(IllegalArgumentException.class, () -> new RechercheOffres(null, null, DEPART, null));
        assertThrows(IllegalArgumentException.class, () -> new RechercheOffres(null, DEPART, ARRIVEE, null));
        assertThrows(IllegalArgumentException.class, () -> new RechercheOffres(null, ARRIVEE, ARRIVEE, null));
        assertThrows(IllegalArgumentException.class, () -> new RechercheOffres(null, null, null, 0));
    }
}
