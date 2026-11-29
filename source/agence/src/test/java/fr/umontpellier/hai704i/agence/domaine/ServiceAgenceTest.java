package fr.umontpellier.hai704i.agence.domaine;

import fr.umontpellier.hai704i.agence.domaine.Reservations.Creation;
import fr.umontpellier.hai704i.agence.domaine.Reservations.Demande;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Le métier de l'agence, sans réseau ni base : composition, marge, tri,
 * identifiants composites et décision face aux pannes partielles.
 */
class ServiceAgenceTest {

    private static final LocalDate ARRIVEE = LocalDate.of(2026, 12, 1);
    private static final LocalDate DEPART = LocalDate.of(2026, 12, 3);
    private static final CriteresRecherche DATEE = new CriteresRecherche("Montpellier", ARRIVEE, DEPART, 2);

    private static ServiceAgence agence(String marge, FournisseurHotel... hotels) {
        return new ServiceAgence(List.of(hotels), new Marge(new BigDecimal(marge)), Runnable::run);
    }

    @Test
    void appliqueLaMargeEtPrefixeLesIdentifiants() {
        var peyrou = new HotelFactice("peyrou").avec("7", "Double", "120.00", "240.00");
        var resultat = agence("0.10", peyrou).rechercher(DATEE);

        var offre = resultat.offres().get(0);
        assertEquals("peyrou:7", offre.id().toString());
        assertEquals(new BigDecimal("132.00"), offre.prixParNuit());
        assertEquals(new BigDecimal("264.00"), offre.prixTotal());
        assertFalse(resultat.estPartiel());
    }

    @Test
    void deuxAgencesAffichentLaMemeChambreADeuxPrix() {
        var peyrou = new HotelFactice("peyrou").avec("7", "Double", "120.00", "240.00");
        assertEquals(new BigDecimal("264.00"), agence("0.10", peyrou).rechercher(DATEE).offres().get(0).prixTotal());
        assertEquals(new BigDecimal("300.00"), agence("0.25", peyrou).rechercher(DATEE).offres().get(0).prixTotal());
    }

    @Test
    void deuxHotelsAvecLesMemesIdentifiantsRestentDistincts() {
        var peyrou = new HotelFactice("peyrou").avec("7", "Double", "120.00", "240.00");
        var saintRoch = new HotelFactice("saint-roch").avec("7", "Double", "100.00", "200.00");
        var ids = agence("0", peyrou, saintRoch).rechercher(DATEE).offres().stream()
                .map(o -> o.id().toString()).toList();
        assertEquals(List.of("saint-roch:7", "peyrou:7"), ids);
    }

    @Test
    void trieParPrixDuSejourPuisParPrixParNuit() {
        var hotel = new HotelFactice("h")
                .avec("a", "A", "100.00", "300.00")
                .avec("b", "B", "90.00", "180.00")
                .avec("c", "C", "80.00", null)      // sans prix total : en dernier
                .avec("d", "D", "95.00", "180.00");
        var ids = agence("0", hotel).rechercher(DATEE).offres().stream().map(o -> o.id().local()).toList();
        assertEquals(List.of("b", "d", "a", "c"), ids);
    }

    @Test
    void conserveLesOffresDesHotelsDeboutEtNommeLesIncidents() {
        var normal = new HotelFactice("peyrou").avec("7", "Double", "120.00", "240.00");
        var lent = new HotelFactice("antigone").enPanne(CauseIncident.DELAI_LECTURE);
        var arrete = new HotelFactice("saint-roch").enPanne(CauseIncident.INJOIGNABLE);

        var resultat = agence("0.10", normal, lent, arrete).rechercher(DATEE);

        assertEquals(1, resultat.offres().size());
        assertTrue(resultat.estPartiel());
        assertEquals(List.of("antigone", "saint-roch"),
                resultat.incidents().stream().map(Incident::fournisseur).toList());
        assertEquals(List.of(CauseIncident.DELAI_LECTURE, CauseIncident.INJOIGNABLE),
                resultat.incidents().stream().map(Incident::cause).toList());
    }

    @Test
    void un500EstUnIncidentDuFournisseur() {
        var normal = new HotelFactice("peyrou").avec("7", "Double", "120.00", "240.00");
        var erreur = new HotelFactice("saint-roch").enPanne(CauseIncident.ERREUR_FOURNISSEUR);
        var resultat = agence("0", normal, erreur).rechercher(DATEE);
        assertEquals(CauseIncident.ERREUR_FOURNISSEUR, resultat.incidents().get(0).cause());
        assertEquals("saint-roch", resultat.incidents().get(0).fournisseur());
    }

    @Test
    void uneListeVideEstUnSuccesEtNonUnEchec() {
        var vide = new HotelFactice("peyrou");
        var arrete = new HotelFactice("saint-roch").enPanne(CauseIncident.INJOIGNABLE);
        var resultat = agence("0", vide, arrete).rechercher(DATEE);
        assertTrue(resultat.offres().isEmpty());
        assertEquals(1, resultat.incidents().size());
    }

    @Test
    void sansAucuneReponseExploitableLaRechercheEchoue() {
        var lent = new HotelFactice("antigone").enPanne(CauseIncident.DELAI_LECTURE);
        var arrete = new HotelFactice("saint-roch").enPanne(CauseIncident.INJOIGNABLE);
        var echec = assertThrows(RechercheImpossible.class, () -> agence("0", lent, arrete).rechercher(DATEE));
        assertEquals(2, echec.incidents().size());
        assertFalse(echec.uniquementDesDelais(), "un arrêt dans le lot : 502, pas 504");
    }

    @Test
    void quandTousLesEchecsSontDesDelaisLaRechercheLeDit() {
        var lent1 = new HotelFactice("a").enPanne(CauseIncident.DELAI_LECTURE);
        var lent2 = new HotelFactice("b").enPanne(CauseIncident.DELAI_CONNEXION);
        var echec = assertThrows(RechercheImpossible.class, () -> agence("0", lent1, lent2).rechercher(DATEE));
        assertTrue(echec.uniquementDesDelais(), "que des délais : 504");
    }

    @Test
    void reserverTransmetLaCleSansLaModifierEtLIdentifiantLocal() {
        var peyrou = new HotelFactice("peyrou").avec("7", "Double", "120.00", "240.00");
        var service = agence("0.25", peyrou);
        Creation creation = service.reserver(new Demande("peyrou:7", ARRIVEE, DEPART, 2, "Hopper", "Grace"), "cle-1");

        assertEquals(List.of("cle-1"), peyrou.clesRecues);
        assertEquals("7", peyrou.demandesRecues.get(0).offreId());
        assertEquals("peyrou:R-1", creation.reservation().reference().toString());
        assertEquals("peyrou:7", creation.reservation().offreId().toString());
        assertEquals(new BigDecimal("300.00"), creation.reservation().prixTotal());
        assertFalse(creation.rejeu());
    }

    @Test
    void leRejeuEstSignaleEtNeCreeRienDePlus() {
        var peyrou = new HotelFactice("peyrou").avec("7", "Double", "120.00", "240.00");
        var service = agence("0", peyrou);
        var demande = new Demande("peyrou:7", ARRIVEE, DEPART, 2, "Hopper", "Grace");
        var premiere = service.reserver(demande, "cle-1");
        var seconde = service.reserver(demande, "cle-1");
        assertTrue(seconde.rejeu());
        assertEquals(premiere.reservation().reference(), seconde.reservation().reference());
    }

    @Test
    void uneOffreDUnHotelInconnuEstUnRefusMetier() {
        var service = agence("0", new HotelFactice("peyrou"));
        var refus = assertThrows(RefusMetier.class,
                () -> service.reserver(new Demande("inconnu:7", ARRIVEE, DEPART, 1, "N", "P"), "k"));
        assertEquals(MotifRefus.OFFRE_INCONNUE, refus.motif());
        var malForme = assertThrows(RefusMetier.class,
                () -> service.reserver(new Demande("7", ARRIVEE, DEPART, 1, "N", "P"), "k"));
        assertEquals(MotifRefus.OFFRE_INCONNUE, malForme.motif());
    }

    @Test
    void uneReferenceDUnHotelInconnuEstInconnue() {
        var service = agence("0", new HotelFactice("peyrou"));
        var refus = assertThrows(RefusMetier.class, () -> service.consulterReservation("ailleurs:R-1"));
        assertEquals(MotifRefus.RESERVATION_INCONNUE, refus.motif());
    }

    @Test
    void consulterUneOffreAppliqueAussiLaMarge() {
        var peyrou = new HotelFactice("peyrou").avec("7", "Double", "120.00", null);
        var offre = agence("0.10", peyrou).consulterOffre("peyrou:7").orElseThrow();
        assertEquals(new BigDecimal("132.00"), offre.prixParNuit());
        assertTrue(agence("0.10", peyrou).consulterOffre("peyrou:99").isEmpty());
        assertTrue(agence("0.10", peyrou).consulterOffre("pas-de-separateur").isEmpty());
    }

    @Test
    void unHotelConfigureDeuxFoisEstRefuse() {
        assertThrows(IllegalArgumentException.class,
                () -> agence("0", new HotelFactice("peyrou"), new HotelFactice("peyrou")));
    }
}
