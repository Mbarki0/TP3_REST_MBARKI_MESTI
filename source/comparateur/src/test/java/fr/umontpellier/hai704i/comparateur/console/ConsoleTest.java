package fr.umontpellier.hai704i.comparateur.console;

import fr.umontpellier.hai704i.comparateur.domaine.AgenceFactice;
import fr.umontpellier.hai704i.comparateur.domaine.Comparateur;
import fr.umontpellier.hai704i.comparateur.domaine.Echecs.Cause;
import fr.umontpellier.hai704i.comparateur.domaine.IntentionsReservation;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Le dialogue de la CLI, joué avec une saisie scriptée sur des agences factices :
 * pas de réseau, pas de base. (La démonstration, elle, est interactive.)
 */
class ConsoleTest {

    private String jouer(Comparateur comparateur, String... lignes) {
        var sortie = new ByteArrayOutputStream();
        var compteur = new int[]{0};
        new Console(comparateur, new IntentionsReservation(() -> "cle-" + (++compteur[0])),
                new BufferedReader(new StringReader(String.join("\n", lignes) + "\n")),
                new PrintStream(sortie, true, StandardCharsets.UTF_8)).executer();
        return sortie.toString(StandardCharsets.UTF_8);
    }

    private static AgenceFactice atlas() {
        return new AgenceFactice("atlas", "0.10").avec("peyrou:7", "Hôtel du Peyrou", "Double", "120.00", "240.00");
    }

    @Test
    void parcoursCompletRechercheReservationEtRetrouver() {
        var atlas = atlas();
        var zenith = new AgenceFactice("zenith", "0.25").avec("peyrou:7", "Hôtel du Peyrou", "Double", "120.00", "240.00");
        String trace = jouer(new Comparateur(List.of(atlas, zenith), Runnable::run),
                "1", "Montpellier", "2026-12-01", "2026-12-03", "2",   // recherche
                "3", "1", "Hopper", "Grace", "",                       // réserver l'offre n°1, personnes par défaut
                "5", "1",                                              // retrouver la réservation de la session
                "0");

        assertTrue(trace.contains("264.00 €"), trace);
        assertTrue(trace.contains("300.00 €"), "la même chambre à deux prix");
        assertTrue(trace.contains("Réservation confirmée."));
        assertTrue(trace.contains("Référence : atlas:peyrou:R-1"));
        assertTrue(trace.contains("Au revoir."));
        assertEquals(List.of("cle-1"), atlas.clesRecues);
    }

    @Test
    void reessayerRenvoieLaMemeCleEtNeCreeRien() {
        var atlas = atlas();
        String trace = jouer(new Comparateur(List.of(atlas), Runnable::run),
                "1", "", "2026-12-01", "2026-12-03", "2",
                "3", "1", "Hopper", "Grace", "",
                "4",
                "0");
        assertEquals(List.of("cle-1", "cle-1"), atlas.clesRecues);
        assertTrue(trace.contains("AUCUNE nouvelle réservation"), trace);
    }

    @Test
    void uneReponsePerdueSeRattrapeEnReessayantAvecLaMemeCle() {
        var atlas = atlas();
        atlas.perdreLaProchaineReponse(); // la réservation est faite, mais la réponse n'arrive pas
        String trace = jouer(new Comparateur(List.of(atlas), Runnable::run),
                "1", "", "2026-12-01", "2026-12-03", "2",
                "3", "1", "Hopper", "Grace", "",
                "4",
                "0");
        assertTrue(trace.contains("Choisissez 4 pour réessayer"), trace);
        assertTrue(trace.contains("AUCUNE nouvelle réservation"), "le second envoi est reconnu comme un rejeu");
        assertEquals(List.of("cle-1", "cle-1"), atlas.clesRecues);
    }

    @Test
    void reessayerSansDemandePrealable() {
        String trace = jouer(new Comparateur(List.of(atlas()), Runnable::run), "4", "0");
        assertTrue(trace.contains("Aucune demande de réservation à réessayer."), trace);
    }

    @Test
    void unRefusMetierEstAfficheAvecSaRaison() {
        var atlas = atlas();
        String trace = jouer(new Comparateur(List.of(atlas), Runnable::run),
                "1", "", "2026-12-01", "2026-12-03", "2",
                "3", "1", "Hopper", "Grace", "",
                "3", "1", "Lovelace", "Ada", "",      // nouvelle intention, même chambre : prise
                "0");
        assertTrue(trace.contains("REFUS (offre deja prise) : Cette chambre est déjà réservée."), trace);
    }

    @Test
    void uneAgenceAbsenteEstNommeeSansInterrompreLaSession() {
        var zenith = new AgenceFactice("zenith", "0.25").enPanne(Cause.AGENCE_INJOIGNABLE);
        String trace = jouer(new Comparateur(List.of(atlas(), zenith), Runnable::run),
                "1", "", "2026-12-01", "2026-12-03", "2", "0");
        assertTrue(trace.contains("Résultat PARTIEL"), trace);
        assertTrue(trace.contains("agence zenith : agence injoignable"), trace);
        assertTrue(trace.contains("264.00 €"));
    }

    @Test
    void saisiesInvalidesRedemandeesEtFinDEntreePropre() {
        String trace = jouer(new Comparateur(List.of(atlas()), Runnable::run),
                "1", "", "01-12-2026", "01/12/2026", "2026-12-03", "zéro", "2");
        assertTrue(trace.contains("date illisible"), trace);
        assertTrue(trace.contains("attendu : un nombre entre 1 et 20"), trace);
        assertTrue(trace.contains("Au revoir."), "la fin de l'entrée termine proprement");
    }
}
