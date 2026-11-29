package fr.umontpellier.hai704i.agence.api;

import fr.umontpellier.hai704i.agence.api.vue.Vues.DemandeReservationVue;
import fr.umontpellier.hai704i.agence.api.vue.Vues.ModificationVue;
import fr.umontpellier.hai704i.agence.api.vue.Vues.ReservationVue;
import fr.umontpellier.hai704i.agence.domaine.Reservations.Creation;
import fr.umontpellier.hai704i.agence.domaine.Reservations.Demande;
import fr.umontpellier.hai704i.agence.domaine.Reservations.Modification;
import fr.umontpellier.hai704i.agence.domaine.Reservations.ReservationAgence;
import fr.umontpellier.hai704i.agence.domaine.ServiceAgence;
import jakarta.validation.Valid;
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

import java.net.URI;

/**
 * Les réservations de l'agence. L'agence relaie vers l'hôtel désigné par la
 * référence composite, en ajoutant son secret ; les statuts de l'hôtel sont
 * conservés (201/200 rejeu, 409, 412, 422…) ou traduits quand la faute est en
 * amont (502/504), voir {@code GestionErreurs}.
 */
@RestController
@RequestMapping("/api/v1/reservations")
public class ReservationsControleur {

    private static final String CLE = "Idempotency-Key";

    private final ServiceAgence service;

    public ReservationsControleur(ServiceAgence service) {
        this.service = service;
    }

    /**
     * {@code 201} + Location à la première création ; {@code 200} + {@code Idempotent-Replay: true}
     * si l'hôtel a reconnu la clé. La même clé circule du comparateur jusqu'à l'hôtel.
     */
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ReservationVue> creer(@RequestHeader(value = CLE, required = false) String cle,
                                                @Valid @RequestBody DemandeReservationVue demande) {
        if (cle == null || cle.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "L'en-tête Idempotency-Key est obligatoire.");
        }
        Creation creation = service.reserver(new Demande(demande.offreId().strip(), demande.arrivee(),
                demande.depart(), demande.personnes(), demande.client().nom(), demande.client().prenom()), cle);

        ReservationVue vue = vue(creation.reservation());
        var reponse = ResponseEntity.status(creation.rejeu() ? HttpStatus.OK : HttpStatus.CREATED)
                .location(URI.create(vue.liens().get("self")));
        if (creation.reservation().version() != null) {
            reponse.eTag(creation.reservation().version());
        }
        if (creation.rejeu()) {
            reponse.header("Idempotent-Replay", "true");
        }
        return reponse.body(vue);
    }

    @GetMapping(value = "/{ref}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ReservationVue> consulter(@PathVariable String ref) {
        return reponse(service.consulterReservation(ref));
    }

    /** Modification conditionnelle : If-Match obligatoire, relayé tel quel à l'hôtel. */
    @PatchMapping(value = "/{ref}", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ReservationVue> modifier(
            @RequestHeader(value = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @PathVariable String ref, @Valid @RequestBody ModificationVue modification) {
        if (ifMatch == null || ifMatch.isBlank()) {
            throw new ResponseStatusException(HttpStatus.PRECONDITION_REQUIRED, "L'en-tête If-Match est obligatoire.");
        }
        if (modification.personnes() == null && modification.client() == null) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT,
                    "La modification doit indiquer le client ou le nombre de personnes.");
        }
        var client = modification.client();
        return reponse(service.modifierReservation(ref, new Modification(modification.personnes(),
                client == null ? null : client.nom(), client == null ? null : client.prenom()), ifMatch));
    }

    /** Annulation idempotente : 204 à chaque fois, l'effet (chambre libérée) ne se produit qu'une fois. */
    @DeleteMapping("/{ref}")
    public ResponseEntity<Void> annuler(@PathVariable String ref) {
        service.annulerReservation(ref);
        return ResponseEntity.noContent().build();
    }

    private static ResponseEntity<ReservationVue> reponse(ReservationAgence reservation) {
        var reponse = ResponseEntity.ok();
        if (reservation.version() != null) {
            reponse.eTag(reservation.version());
        }
        return reponse.body(vue(reservation));
    }

    private static ReservationVue vue(ReservationAgence r) {
        String self = ServletUriComponentsBuilder.fromCurrentContextPath()
                .pathSegment("api", "v1", "reservations", r.reference().toString())
                .build().encode().toUriString();
        return ReservationVue.depuis(r, self, OffresControleur.lien(r.offreId().toString()));
    }
}
