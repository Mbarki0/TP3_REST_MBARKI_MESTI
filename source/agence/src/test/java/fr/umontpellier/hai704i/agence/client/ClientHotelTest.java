package fr.umontpellier.hai704i.agence.client;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import fr.umontpellier.hai704i.agence.domaine.CauseIncident;
import fr.umontpellier.hai704i.agence.domaine.CriteresRecherche;
import fr.umontpellier.hai704i.agence.domaine.FournisseurIndisponible;
import fr.umontpellier.hai704i.agence.domaine.MotifRefus;
import fr.umontpellier.hai704i.agence.domaine.RefusMetier;
import fr.umontpellier.hai704i.agence.domaine.Reservations.DemandeHotel;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Le TRANSPORT de l'agence face à de faux hôtels HTTP locaux (serveur du JDK) :
 * c'est le seul test qui ouvre des sockets, et il ne touche que la traduction
 * statut/en-têtes/pannes → vocabulaire du métier. Le métier, lui, est testé sans
 * réseau dans {@code ServiceAgenceTest}.
 */
class ClientHotelTest {

    private static final Duration CONNEXION = Duration.ofMillis(500);
    private static final Duration LECTURE = Duration.ofMillis(400);
    private static final CriteresRecherche TOUT = new CriteresRecherche(null, null, null, null);

    private HttpServer serveur;
    private final List<String> entetesRecus = new CopyOnWriteArrayList<>();

    @AfterEach
    void arreter() {
        if (serveur != null) {
            serveur.stop(0);
        }
    }

    private interface Reponse {
        void envoyer(HttpExchange echange) throws IOException, InterruptedException;
    }

    private ClientHotel hotel(Reponse reponse) throws IOException {
        serveur = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        serveur.setExecutor(Executors.newCachedThreadPool());
        serveur.createContext("/", echange -> {
            entetesRecus.add("Authorization=" + echange.getRequestHeaders().getFirst("Authorization"));
            entetesRecus.add("Idempotency-Key=" + echange.getRequestHeaders().getFirst("Idempotency-Key"));
            try {
                reponse.envoyer(echange);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (IOException fermeeParLeClient) {
                // le client a abandonné après son délai : normal dans le test du délai
            } finally {
                echange.close();
            }
        });
        serveur.start();
        return client("http://127.0.0.1:" + serveur.getAddress().getPort());
    }

    private static ClientHotel client(String base) {
        return new ClientHotel("peyrou", base, "demo-atlas", RestClient.builder(), CONNEXION, LECTURE, 50, 5);
    }

    private static void json(HttpExchange echange, int statut, String type, String corps, String... entetes)
            throws IOException {
        byte[] octets = corps.getBytes(StandardCharsets.UTF_8);
        echange.getResponseHeaders().set("Content-Type", type);
        for (int i = 0; i + 1 < entetes.length; i += 2) {
            echange.getResponseHeaders().set(entetes[i], entetes[i + 1]);
        }
        echange.sendResponseHeaders(statut, octets.length);
        echange.getResponseBody().write(octets);
    }

    private static final String PAGE = """
            {"elements":[{"id":"7","hotel":{"id":"peyrou","nom":"Hôtel du Peyrou","ville":"Montpellier",
            "etoiles":4},"chambre":"Double","capacite":2,"prixParNuit":"120.00","prixTotal":"240.00",
            "devise":"EUR","liens":{}}],"page":0,"taille":50,"total":1,"liens":{}}""";

    private static final String RESERVATION = """
            {"reference":"R-1","statut":"CONFIRMEE","offreId":"7","arrivee":"2026-12-01","depart":"2026-12-03",
            "personnes":2,"client":{"nom":"Hopper","prenom":"Grace"},"prixTotal":"240.00","devise":"EUR",
            "liens":{}}""";

    private static DemandeHotel demande() {
        return new DemandeHotel("7", LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 3), 2, "Hopper", "Grace");
    }

    @Test
    void succesLuEtConverti() throws IOException {
        var offres = hotel(e -> json(e, 200, "application/json", PAGE)).rechercher(TOUT);
        assertEquals(1, offres.size());
        assertEquals("peyrou", offres.get(0).hotelId());
        assertEquals("240.00", offres.get(0).prixTotal().toPlainString());
    }

    @Test
    void hotelArreteEstInjoignable() throws IOException {
        int port;
        try (var libre = new ServerSocket(0)) {
            port = libre.getLocalPort();
        } // le port est maintenant fermé : personne n'y écoute
        var panne = assertThrows(FournisseurIndisponible.class,
                () -> client("http://127.0.0.1:" + port).rechercher(TOUT));
        assertEquals(CauseIncident.INJOIGNABLE, panne.incident().cause());
        assertEquals("peyrou", panne.incident().fournisseur());
    }

    @Test
    void hotelLentEstUnDelaiDepasseEtNonUnePanne() throws IOException {
        var hotel = hotel(e -> {
            Thread.sleep(LECTURE.toMillis() * 4); // côté SERVEUR factice : simule un hôtel lent
            json(e, 200, "application/json", PAGE);
        });
        long debut = System.nanoTime();
        var panne = assertThrows(FournisseurIndisponible.class, () -> hotel.rechercher(TOUT));
        long dureeMs = (System.nanoTime() - debut) / 1_000_000;
        assertEquals(CauseIncident.DELAI_LECTURE, panne.incident().cause());
        assertTrue(dureeMs < LECTURE.toMillis() * 3, "le client n'attend pas au-delà de son délai : " + dureeMs);
    }

    @Test
    void reponse500EstUneErreurDuFournisseur() throws IOException {
        var panne = assertThrows(FournisseurIndisponible.class, () -> hotel(e -> json(e, 500,
                "application/problem+json", "{\"status\":500,\"detail\":\"panne simulée\"}")).rechercher(TOUT));
        assertEquals(CauseIncident.ERREUR_FOURNISSEUR, panne.incident().cause());
        assertTrue(panne.incident().detail().contains("500"));
    }

    @Test
    void conflitTraduitEnRefusMetierAvecLeDetailDeLHotel() throws IOException {
        var hotel = hotel(e -> json(e, 409, "application/problem+json", """
                {"type":"https://hai704i.example/probleme/offre-deja-prise","title":"Offre déjà prise",
                "status":409,"detail":"Cette chambre est déjà réservée."}"""));
        var refus = assertThrows(RefusMetier.class, () -> hotel.reserver(demande(), "cle-1"));
        assertEquals(MotifRefus.OFFRE_DEJA_PRISE, refus.motif());
        assertEquals("Cette chambre est déjà réservée.", refus.getMessage());
    }

    @Test
    void secretRefuseParLHotel() throws IOException {
        var hotel = hotel(e -> json(e, 401, "application/problem+json", "{\"status\":401}",
                "WWW-Authenticate", "Bearer realm=\"hotel\""));
        var refus = assertThrows(RefusMetier.class, () -> hotel.reserver(demande(), "cle-1"));
        assertEquals(MotifRefus.AGENCE_NON_AUTORISEE, refus.motif());
        assertFalse(refus.getMessage().contains("demo-atlas"), "le secret ne fuit pas dans les messages");
    }

    @Test
    void creationPuisRejeuLusDepuisStatutEtEntetes() throws IOException {
        var hotel = hotel(e -> {
            boolean rejeu = "cle-rejouee".equals(e.getRequestHeaders().getFirst("Idempotency-Key"));
            json(e, rejeu ? 200 : 201, "application/json", RESERVATION, "Location", "http://h/api/v1/reservations/R-1",
                    "ETag", "\"1\"", "Idempotent-Replay", rejeu ? "true" : "false");
        });
        var creation = hotel.reserver(demande(), "cle-neuve");
        assertFalse(creation.rejeu());
        assertEquals("http://h/api/v1/reservations/R-1", creation.emplacement());
        assertEquals("\"1\"", creation.reservation().version());
        assertTrue(entetesRecus.contains("Authorization=Bearer demo-atlas"));
        assertTrue(entetesRecus.contains("Idempotency-Key=cle-neuve"), "la clé est transmise telle quelle");

        assertTrue(hotel.reserver(demande(), "cle-rejouee").rejeu());
    }

    @Test
    void offreInconnueEstUneReponseVide() throws IOException {
        var hotel = hotel(e -> json(e, 404, "application/problem+json", "{\"status\":404}"));
        assertTrue(hotel.consulter("99").isEmpty());
    }
}
