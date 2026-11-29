package fr.umontpellier.hai704i.agence.api;

import fr.umontpellier.hai704i.agence.api.vue.Vues.IncidentVue;
import fr.umontpellier.hai704i.agence.api.vue.Vues.OffreVue;
import fr.umontpellier.hai704i.agence.api.vue.Vues.PageOffresVue;
import fr.umontpellier.hai704i.agence.configuration.ProprietesAgence;
import fr.umontpellier.hai704i.agence.domaine.CriteresRecherche;
import fr.umontpellier.hai704i.agence.domaine.ResultatRecherche;
import fr.umontpellier.hai704i.agence.domaine.ServiceAgence;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.time.LocalDate;
import java.util.Map;

/**
 * Lecture des offres de l'agence : la recherche agrégée, une offre, sa photo.
 */
@RestController
@RequestMapping("/api/v1/offres")
public class OffresControleur {

    private final ServiceAgence service;
    private final String agence;

    public OffresControleur(ServiceAgence service, ProprietesAgence proprietes) {
        this.service = service;
        this.agence = proprietes.id();
    }

    /**
     * {@code 200} dès qu'au moins un hôtel a répondu, avec les incidents des autres.
     * Si aucun n'a répondu : {@code 502} ou {@code 504} (voir {@code GestionErreurs}).
     */
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public PageOffresVue rechercher(
            @RequestParam(required = false) String ville,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate arrivee,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate depart,
            @RequestParam(required = false) Integer personnes) {
        ResultatRecherche resultat = service.rechercher(new CriteresRecherche(ville, arrivee, depart, personnes));
        var elements = resultat.offres().stream()
                .map(offre -> OffreVue.depuis(offre, lien(offre.id().toString())))
                .toList();
        var incidents = resultat.incidents().stream().map(IncidentVue::depuis).toList();
        String self = ServletUriComponentsBuilder.fromCurrentRequest().build().toUriString();
        return new PageOffresVue(agence, elements, elements.size(), resultat.estPartiel(), incidents,
                Map.of("self", self));
    }

    @GetMapping(value = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public OffreVue uneOffre(@PathVariable String id) {
        return service.consulterOffre(id)
                .map(offre -> OffreVue.depuis(offre, lien(offre.id().toString())))
                .orElseThrow(() -> new OffreIntrouvable(id));
    }

    /**
     * Relais de la photo : le comparateur ne connaît pas l'adresse des hôtels, et ne
     * doit pas la connaître. Le type, la longueur et l'ETag de l'hôtel sont conservés.
     */
    @GetMapping(value = "/{id}/photo", produces = MediaType.IMAGE_JPEG_VALUE)
    public ResponseEntity<byte[]> photo(@PathVariable String id) {
        var photo = service.photo(id).orElseThrow(() -> new OffreIntrouvable(id));
        var reponse = ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(photo.typeMedia()))
                .contentLength(photo.octets().length);
        if (photo.version() != null) {
            reponse.eTag(photo.version());
        }
        return reponse.body(photo.octets());
    }

    static String lien(String idOffre) {
        return ServletUriComponentsBuilder.fromCurrentContextPath()
                .pathSegment("api", "v1", "offres", idOffre)
                .build().encode().toUriString();
    }

    /** Offre inconnue de l'agence : identifiant mal formé, hôtel inconnu, ou offre absente chez l'hôtel. */
    static final class OffreIntrouvable extends RuntimeException {
        OffreIntrouvable(String id) {
            super("Aucune offre « " + id + " » dans cette agence.");
        }
    }
}
