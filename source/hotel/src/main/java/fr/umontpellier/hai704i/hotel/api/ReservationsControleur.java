package fr.umontpellier.hai704i.hotel.api;

import fr.umontpellier.hai704i.hotel.api.vue.DemandesReservation;
import fr.umontpellier.hai704i.hotel.api.vue.ReservationVue;
import fr.umontpellier.hai704i.hotel.domaine.Reservation;
import fr.umontpellier.hai704i.hotel.service.ServiceReservations;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import tools.jackson.databind.JsonNode;

import java.net.URI;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

@RestController
@RequestMapping("/api/v1/reservations")
public class ReservationsControleur {

    private static final String CLE_REJEU = "Idempotency-Key";
    private static final Pattern ETAG_VERSION = Pattern.compile("(?:W/)?\"[0-9]+\"");

    private final ServiceReservations service;
    private final AuthentificationAgences authentification;

    public ReservationsControleur(ServiceReservations service, AuthentificationAgences authentification) {
        this.service = service;
        this.authentification = authentification;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ReservationVue> creer(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String secret,
            @RequestHeader(value = CLE_REJEU, required = false) String cle,
            @RequestBody JsonNode corps) {
        String agence = authentification.verifier(secret);
        if (cle == null || cle.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "L'en-tête Idempotency-Key est obligatoire.");
        }

        var creation = service.creer(agence, cle.strip(), DemandesReservation.lireCreation(corps));
        ReservationVue vue = vue(creation.reservation());
        var reponse = ResponseEntity.status(creation.rejeu() ? HttpStatus.OK : HttpStatus.CREATED)
                .location(URI.create(vue.liens().get("self")))
                .eTag(etag(creation.reservation()));
        if (creation.rejeu()) {
            reponse.header("Idempotent-Replay", "true");
        }
        return reponse.body(vue);
    }

    @GetMapping(value = "/{ref}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ReservationVue> consulter(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String secret,
            @PathVariable String ref) {
        return reponse(service.consulter(authentification.verifier(secret), ref));
    }

    @PatchMapping(value = "/{ref}", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ReservationVue> modifier(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String secret,
            @RequestHeader(value = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @PathVariable String ref, @RequestBody JsonNode corps) {
        String agence = authentification.verifier(secret);
        List<String> versions = lireVersions(ifMatch);
        var modification = DemandesReservation.lireModification(corps);
        return reponse(service.modifier(agence, ref, versions, modification.client(), modification.personnes()));
    }

    @DeleteMapping("/{ref}")
    public ResponseEntity<Void> annuler(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String secret,
            @PathVariable String ref) {
        service.annuler(authentification.verifier(secret), ref);
        return ResponseEntity.noContent().build();
    }

    private static List<String> lireVersions(String condition) {
        if (condition == null) {
            throw new ResponseStatusException(HttpStatus.PRECONDITION_REQUIRED, "L'en-tête If-Match est obligatoire.");
        }
        List<String> jetons = Arrays.stream(condition.split(",", -1)).map(String::strip).toList();
        if (jetons.stream().anyMatch(jeton -> !ETAG_VERSION.matcher(jeton).matches())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "If-Match doit contenir une ou plusieurs versions explicites entre guillemets.");
        }
        return jetons.stream().filter(jeton -> !jeton.startsWith("W/"))
                .map(jeton -> jeton.substring(1, jeton.length() - 1))
                .toList();
    }

    private static ResponseEntity<ReservationVue> reponse(Reservation reservation) {
        return ResponseEntity.ok().eTag(etag(reservation)).body(vue(reservation));
    }

    private static String etag(Reservation reservation) {
        return "\"" + reservation.version() + "\"";
    }

    private static ReservationVue vue(Reservation reservation) {
        return ReservationVue.depuis(reservation, lien("reservations", reservation.reference()),
                lien("offres", reservation.offreId()));
    }

    private static String lien(String collection, String id) {
        return ServletUriComponentsBuilder.fromCurrentContextPath()
                .pathSegment("api", "v1", collection, id).build().encode().toUriString();
    }
}
