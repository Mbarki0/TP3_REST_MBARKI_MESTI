package fr.umontpellier.hai704i.hotel.service;

import fr.umontpellier.hai704i.hotel.depot.memoire.DepotReservationsMemoire;
import fr.umontpellier.hai704i.hotel.domaine.CatalogueOffres;
import fr.umontpellier.hai704i.hotel.domaine.ClientReservation;
import fr.umontpellier.hai704i.hotel.domaine.DemandeReservation;
import fr.umontpellier.hai704i.hotel.domaine.Offre;
import fr.umontpellier.hai704i.hotel.domaine.PeriodeSejour;
import fr.umontpellier.hai704i.hotel.domaine.RechercheOffres;
import fr.umontpellier.hai704i.hotel.domaine.RefusReservation;
import fr.umontpellier.hai704i.hotel.domaine.Reservation;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static fr.umontpellier.hai704i.hotel.domaine.RefusReservation.Motif.*;
import static org.junit.jupiter.api.Assertions.*;

class ServiceReservationsTest {

    private static final LocalDate ARRIVEE = LocalDate.of(2026, 12, 1);
    private static final LocalDate DEPART = ARRIVEE.plusDays(2);
    private static final ClientReservation CLIENT = new ClientReservation("Lovelace", "Ada");
    private static final DemandeReservation DEMANDE = demande(ARRIVEE, DEPART, 2);
    private static final Offre OFFRE = new Offre("7", "Double", 2, new BigDecimal("120.00"));

    private final ServiceReservations service = new ServiceReservations(
            new CatalogueOffres("Montpellier", List.of(OFFRE)), new DepotReservationsMemoire());

    @Test
    void conserveLaReferenceEtRendLEtatCourantSurRejeu() {
        var premiere = service.creer("atlas", "cle", DEMANDE);
        assertFalse(premiere.rejeu());
        String reference = premiere.reservation().reference();
        assertEquals(new BigDecimal("240.00"), premiere.reservation().prixTotal());

        service.modifier("atlas", reference, List.of("1"), null, 1);
        var rejeu = service.creer("atlas", "cle", DEMANDE);
        assertTrue(rejeu.rejeu());
        assertEquals(reference, rejeu.reservation().reference());
        assertEquals(2, rejeu.reservation().version());
        assertEquals(1, rejeu.reservation().personnes());

        assertEquals(CLE_REUTILISEE, assertThrows(RefusReservation.class,
                () -> service.creer("atlas", "cle", demande(ARRIVEE, DEPART, 1))).motif());
    }

    @Test
    void distingueLesClesDeDeuxAgencesEtLesDroitsSurUneReference() {
        var atlas = service.creer("atlas", "meme-cle", DEMANDE).reservation();
        var zenith = service.creer("zenith", "meme-cle", demande(DEPART, DEPART.plusDays(1), 1));
        assertFalse(zenith.rejeu());
        assertNotEquals(atlas.reference(), zenith.reservation().reference());
        assertEquals(ACCES_REFUSE, assertThrows(RefusReservation.class,
                () -> service.consulter("zenith", atlas.reference())).motif());
    }

    @Test
    void miseAJourConditionnellePreserveLaDerniereVersion() {
        var premiere = service.creer("atlas", "cle", DEMANDE).reservation();
        var modifiee = service.modifier("atlas", premiere.reference(), List.of("1"), null, 1);
        assertEquals(2, modifiee.version());
        assertEquals(VERSION_PERIMEE, assertThrows(RefusReservation.class,
                () -> service.modifier("atlas", premiere.reference(), List.of("1"), null, 2)).motif());
        assertEquals(modifiee, service.consulter("atlas", premiere.reference()));
    }

    @Test
    void annulerDeuxFoisLibereLaChambreUneSeuleFois() {
        var premiere = service.creer("atlas", "cle", DEMANDE).reservation();
        var recherche = new RechercheOffres("Montpellier", ARRIVEE, DEPART, 2);
        assertTrue(service.rechercherOffres(recherche).isEmpty());
        assertEquals(OFFRE_DEJA_PRISE, assertThrows(RefusReservation.class,
                () -> service.creer("zenith", "autre-cle", DEMANDE)).motif());

        service.annuler("atlas", premiere.reference());
        service.annuler("atlas", premiere.reference());
        var annulee = service.consulter("atlas", premiere.reference());
        assertEquals(Reservation.Statut.ANNULEE, annulee.statut());
        assertEquals(2, annulee.version());
        assertEquals(annulee, service.creer("atlas", "cle", DEMANDE).reservation());
        assertEquals(List.of(OFFRE), service.rechercherOffres(recherche));
    }

    @Test
    void deuxClesConcurrentesNeConsommentQuUneChambre() throws Exception {
        var departCommun = new CountDownLatch(1);
        var threads = Executors.newFixedThreadPool(2);
        try {
            var atlas = threads.submit(() -> tenterApresSignal(departCommun, "atlas"));
            var zenith = threads.submit(() -> tenterApresSignal(departCommun, "zenith"));
            departCommun.countDown();
            assertNotEquals(atlas.get(5, TimeUnit.SECONDS), zenith.get(5, TimeUnit.SECONDS));
        } finally {
            threads.shutdownNow();
        }
    }

    private boolean tenterApresSignal(CountDownLatch signal, String agence) throws InterruptedException {
        assertTrue(signal.await(5, TimeUnit.SECONDS));
        try {
            service.creer(agence, agence, DEMANDE);
            return true;
        } catch (RefusReservation refus) {
            assertEquals(OFFRE_DEJA_PRISE, refus.motif());
            return false;
        }
    }

    private static DemandeReservation demande(LocalDate arrivee, LocalDate depart, int personnes) {
        return new DemandeReservation("7", new PeriodeSejour(arrivee, depart), personnes, CLIENT);
    }
}
