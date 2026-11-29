package fr.umontpellier.hai704i.agence.domaine;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Marge, identifiant composite et critères : les règles élémentaires. */
class ValeursTest {

    @Test
    void margeEnDecimalArrondieAuCentimeDemiVersLeHaut() {
        var dix = new Marge(new BigDecimal("0.10"));
        assertEquals(new BigDecimal("264.00"), dix.appliquer(new BigDecimal("240.00")));
        // 33.33 × 1.10 = 36.663 → 36.66 ; 10.05 × 1.10 = 11.055 → 11.06 (demi vers le haut)
        assertEquals(new BigDecimal("36.66"), dix.appliquer(new BigDecimal("33.33")));
        assertEquals(new BigDecimal("11.06"), dix.appliquer(new BigDecimal("10.05")));
        assertEquals(new BigDecimal("300.00"), new Marge(new BigDecimal("0.25")).appliquer(new BigDecimal("240")));
        assertNull(dix.appliquer(null));
    }

    @Test
    void margeNegativeRefusee() {
        assertThrows(IllegalArgumentException.class, () -> new Marge(new BigDecimal("-0.01")));
    }

    @Test
    void identifiantCompositeSeDecomposeAuPremierSeparateur() {
        var id = IdentifiantComposite.lire("peyrou:R-12:3").orElseThrow();
        assertEquals("peyrou", id.hotel());
        assertEquals("R-12:3", id.local());
        assertEquals("peyrou:R-12:3", id.toString());
        assertTrue(IdentifiantComposite.lire(":7").isEmpty());
        assertTrue(IdentifiantComposite.lire("peyrou:").isEmpty());
        assertTrue(IdentifiantComposite.lire("7").isEmpty());
        assertTrue(IdentifiantComposite.lire(null).isEmpty());
    }

    @Test
    void criteresIncoherentsRefusesAvantToutAppel() {
        var jour = LocalDate.of(2026, 12, 1);
        assertThrows(CriteresRecherche.CriteresInvalides.class, () -> new CriteresRecherche(null, jour, null, null));
        assertThrows(CriteresRecherche.CriteresInvalides.class, () -> new CriteresRecherche(null, jour, jour, null));
        assertThrows(CriteresRecherche.CriteresInvalides.class, () -> new CriteresRecherche(null, null, null, 0));
        assertNull(new CriteresRecherche("  ", null, null, null).ville());
    }
}
