package fr.umontpellier.hai704i.hotel.api;

import fr.umontpellier.hai704i.hotel.api.vue.OffreVue;
import fr.umontpellier.hai704i.hotel.api.vue.PageOffresVue;
import fr.umontpellier.hai704i.hotel.configuration.PhotosDemonstration;
import fr.umontpellier.hai704i.hotel.domaine.CatalogueOffres;
import fr.umontpellier.hai704i.hotel.domaine.IdentiteHotel;
import fr.umontpellier.hai704i.hotel.domaine.Offre;
import fr.umontpellier.hai704i.hotel.domaine.OffreIntrouvable;
import fr.umontpellier.hai704i.hotel.domaine.RechercheOffres;
import fr.umontpellier.hai704i.hotel.service.ServiceReservations;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/v1/offres")
public class OffresControleur {

    private final CatalogueOffres catalogue;
    private final ServiceReservations reservations;
    private final PhotosDemonstration photos;
    private final OffreVue.HotelVue hotelVue;

    public OffresControleur(CatalogueOffres catalogue, ServiceReservations reservations,
                            IdentiteHotel hotel, PhotosDemonstration photos) {
        this.catalogue = catalogue;
        this.reservations = reservations;
        this.photos = photos;
        this.hotelVue = new OffreVue.HotelVue(hotel.id(), hotel.nom(), hotel.ville(), hotel.etoiles());
    }

    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public PageOffresVue rechercher(
            @RequestParam(required = false) String ville,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate arrivee,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate depart,
            @RequestParam(required = false) Integer personnes,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int taille) {
        if (page < 0 || taille < 1) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT,
                    "La page doit être positive ou nulle et la taille strictement positive");
        }

        RechercheOffres recherche = lireRecherche(ville, arrivee, depart, personnes);
        List<Offre> offres = reservations.rechercherOffres(recherche);
        int debut = (int) Math.min(offres.size(), (long) page * taille);
        int fin = (int) Math.min(offres.size(), (long) debut + taille);
        List<OffreVue> elements = offres.subList(debut, fin).stream()
                .map(offre -> vue(offre, recherche.prixTotal(offre)))
                .toList();

        String self = ServletUriComponentsBuilder.fromCurrentRequest()
                .replaceQueryParam("page", page)
                .replaceQueryParam("taille", taille)
                .build().toUriString();
        return new PageOffresVue(elements, page, taille, offres.size(), Map.of("self", self));
    }

    @GetMapping(value = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public OffreVue uneOffre(@PathVariable String id) {
        return vue(trouverOffre(id), Optional.empty());
    }

    @GetMapping(value = "/{id}/photo", produces = MediaType.IMAGE_JPEG_VALUE)
    public ResponseEntity<byte[]> photo(@PathVariable String id) {
        var photo = photos.pourCapacite(trouverOffre(id).capacite());
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_JPEG)
                .contentLength(photo.octets().length)
                .eTag(photo.etag())
                .body(photo.octets());
    }

    private static RechercheOffres lireRecherche(String ville, LocalDate arrivee,
                                                 LocalDate depart, Integer personnes) {
        try {
            return new RechercheOffres(ville, arrivee, depart, personnes);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, e.getMessage(), e);
        }
    }

    private Offre trouverOffre(String id) {
        return catalogue.trouver(id)
                .orElseThrow(() -> new OffreIntrouvable(id));
    }

    private OffreVue vue(Offre offre, Optional<BigDecimal> prixTotal) {
        String self = ServletUriComponentsBuilder.fromCurrentContextPath()
                .pathSegment("api", "v1", "offres", offre.id())
                .build().encode().toUriString();
        return new OffreVue(offre.id(), hotelVue, offre.chambre(), offre.capacite(),
                montant(offre.prixParNuit()), prixTotal.map(OffresControleur::montant).orElse(null),
                "EUR", Map.of("self", self, "photo", self + "/photo"));
    }

    private static String montant(BigDecimal prix) {
        return prix.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}
