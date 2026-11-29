package fr.umontpellier.hai704i.comparateur.domaine;

import fr.umontpellier.hai704i.comparateur.domaine.Echecs.Cause;
import fr.umontpellier.hai704i.comparateur.domaine.IntentionsReservation.Intention;
import fr.umontpellier.hai704i.comparateur.domaine.Modele.Criteres;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Le métier du comparateur, sans réseau : agrégation, classement, agences absentes, clés. */
class ComparateurTest {

    private static final LocalDate ARRIVEE = LocalDate.of(2026, 12, 1);
    private static final LocalDate DEPART = LocalDate.of(2026, 12, 3);
    private static final Criteres CRITERES = new Criteres("Montpellier", ARRIVEE, DEPART, 2);

    private static Comparateur comparateur(Agence... agences) {
        return new Comparateur(List.of(agences), Runnable::run);
    }

    @Test
    void laMemeChambreApparaitADeuxPrixClassesParPrixDuSejour() {
        var atlas = new AgenceFactice("atlas", "0.10").avec("peyrou:7", "Hôtel du Peyrou", "Double", "120.00", "240.00");
        var zenith = new AgenceFactice("zenith", "0.25").avec("peyrou:7", "Hôtel du Peyrou", "Double", "120.00", "240.00");

        var resultat = comparateur(zenith, atlas).rechercher(CRITERES);

        assertEquals(List.of("atlas", "zenith"), resultat.offres().stream().map(Modele.Offre::agence).toList());
        assertEquals(new BigDecimal("264.00"), resultat.offres().get(0).prixTotal());
        assertEquals(new BigDecimal("300.00"), resultat.offres().get(1).prixTotal());
        assertTrue(resultat.incidents().isEmpty());
    }

    @Test
    void uneAgenceAbsenteLaisseLesResultatsDesAutres() {
        var atlas = new AgenceFactice("atlas", "0.10").avec("peyrou:7", "Peyrou", "Double", "120.00", "240.00");
        var zenith = new AgenceFactice("zenith", "0.25").enPanne(Cause.AGENCE_INJOIGNABLE);

        var resultat = comparateur(atlas, zenith).rechercher(CRITERES);

        assertEquals(1, resultat.offres().size());
        assertEquals(1, resultat.agencesRepondues());
        assertFalse(resultat.aucuneReponse());
        assertEquals("agence zenith", resultat.incidents().get(0).source());
        assertEquals("AGENCE_INJOIGNABLE", resultat.incidents().get(0).cause());
    }

    @Test
    void lesIncidentsDHotelsSignalesParUneAgenceRemontent() {
        var atlas = new AgenceFactice("atlas", "0.10").avec("peyrou:7", "Peyrou", "Double", "120.00", "240.00")
                .avecIncidentHotel("antigone", "DELAI_LECTURE");
        var resultat = comparateur(atlas).rechercher(CRITERES);
        assertEquals("agence atlas → hôtel antigone", resultat.incidents().get(0).source());
    }

    @Test
    void sansAucuneAgenceDisponibleLeResultatLeDit() {
        var atlas = new AgenceFactice("atlas", "0.10").enPanne(Cause.AGENCE_DELAI);
        var zenith = new AgenceFactice("zenith", "0.25").enPanne(Cause.HOTEL_INDISPONIBLE);
        var resultat = comparateur(atlas, zenith).rechercher(CRITERES);
        assertTrue(resultat.aucuneReponse());
        assertEquals(2, resultat.incidents().size());
    }

    @Test
    void reserverPasseLaCleALAgenceQuiAPublieLOffre() {
        var atlas = new AgenceFactice("atlas", "0.10").avec("peyrou:7", "Peyrou", "Double", "120.00", "240.00");
        var zenith = new AgenceFactice("zenith", "0.25").avec("peyrou:7", "Peyrou", "Double", "120.00", "240.00");
        var service = comparateur(atlas, zenith);
        var intention = new Intention("zenith", "peyrou:7", ARRIVEE, DEPART, 2, "Hopper", "Grace");

        var obtenue = service.reserver(intention, "cle-1");

        assertEquals(List.of("cle-1"), zenith.clesRecues);
        assertTrue(atlas.clesRecues.isEmpty());
        assertEquals("zenith:peyrou:R-1", obtenue.reservation().referenceComplete().toString());
        assertEquals(new BigDecimal("300.00"), obtenue.reservation().prixTotal());
    }

    @Test
    void laReferenceCompleteSeRelitCommeElleSAffiche() {
        var reference = ReferenceComparateur.lire("atlas:peyrou:R-12").orElseThrow();
        assertEquals("atlas", reference.agence());
        assertEquals("peyrou:R-12", reference.reference());
        assertTrue(ReferenceComparateur.lire("sans-separateur").isEmpty());
        assertTrue(ReferenceComparateur.lire(":x").isEmpty());
    }

    @Test
    void criteresSansDatesRefuses() {
        assertThrows(IllegalArgumentException.class, () -> new Criteres(null, null, DEPART, 1));
        assertThrows(IllegalArgumentException.class, () -> new Criteres(null, DEPART, ARRIVEE, 1));
        assertThrows(IllegalArgumentException.class, () -> new Criteres(null, ARRIVEE, DEPART, 0));
    }

    @Test
    void memeIntentionMemeCleNouvelleIntentionNouvelleCle() {
        var compteur = new AtomicInteger();
        var intentions = new IntentionsReservation(() -> "cle-" + compteur.incrementAndGet());
        var a = new Intention("atlas", "peyrou:7", ARRIVEE, DEPART, 2, "Hopper", "Grace");
        var memeA = new Intention("atlas", "peyrou:7", ARRIVEE, DEPART, 2, "Hopper", "Grace");
        var autre = new Intention("atlas", "peyrou:7", ARRIVEE, DEPART, 1, "Hopper", "Grace");

        String premiere = intentions.clePour(a);
        assertEquals(premiere, intentions.clePour(memeA), "réessayer la même intention réutilise la clé");
        String nouvelle = intentions.clePour(autre);
        assertNotEquals(premiere, nouvelle, "une intention différente reçoit une nouvelle clé");
        assertNotEquals(premiere, intentions.clePour(a), "revenir à l'ancienne intention est une nouvelle intention");
    }

    @Test
    void unRejeuAvecLaMemeCleNeCreeRienDePlus() {
        var atlas = new AgenceFactice("atlas", "0.10").avec("peyrou:7", "Peyrou", "Double", "120.00", "240.00");
        var service = comparateur(atlas);
        var intention = new Intention("atlas", "peyrou:7", ARRIVEE, DEPART, 2, "Hopper", "Grace");
        var premiere = service.reserver(intention, "k");
        var seconde = service.reserver(intention, "k");
        assertFalse(premiere.rejeu());
        assertTrue(seconde.rejeu());
        assertEquals(premiere.reservation().reference(), seconde.reservation().reference());
    }
}
