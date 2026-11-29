package fr.umontpellier.hai704i.agence.api.vue;

import com.fasterxml.jackson.annotation.JsonInclude;
import fr.umontpellier.hai704i.agence.domaine.Incident;
import fr.umontpellier.hai704i.agence.domaine.OffreAgence;
import fr.umontpellier.hai704i.agence.domaine.Reservations.ReservationAgence;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Les représentations publiées par l'agence (DTO HTTP).
 *
 * <p>Ce qui circule : identifiants composites, prix AVEC marge, liens vers des URI
 * de l'agence. Ce qui ne circule pas : le prix de base de l'hôtel, l'adresse des
 * hôtels, le secret de l'agence, la clé d'idempotence.
 */
public final class Vues {

    private Vues() {
    }

    public static final String DEVISE = "EUR";

    public record HotelVue(String id, String nom, String ville, int etoiles) {
    }

    public record OffreVue(String id, HotelVue hotel, String chambre, int capacite, String prixParNuit,
                           @JsonInclude(JsonInclude.Include.NON_NULL) String prixTotal, String devise,
                           Map<String, String> liens) {

        public static OffreVue depuis(OffreAgence o, String self) {
            return new OffreVue(o.id().toString(), new HotelVue(o.hotelId(), o.hotelNom(), o.ville(), o.etoiles()),
                    o.chambre(), o.capacite(), montant(o.prixParNuit()), montant(o.prixTotal()), DEVISE,
                    Map.of("self", self, "photo", self + "/photo"));
        }
    }

    public record IncidentVue(String fournisseur, String cause, String detail) {

        public static IncidentVue depuis(Incident i) {
            return new IncidentVue(i.fournisseur(), i.cause().name(), i.detail());
        }
    }

    /**
     * Enveloppe de la recherche. {@code partiel} et {@code incidents} disent
     * explicitement ce qui manque : un résultat incomplet n'est jamais silencieux.
     */
    public record PageOffresVue(String agence, List<OffreVue> elements, int total, boolean partiel,
                                List<IncidentVue> incidents, Map<String, String> liens) {
    }

    public record ClientVue(@NotBlank(message = "le nom est obligatoire") String nom,
                            @NotBlank(message = "le prénom est obligatoire") String prenom) {
    }

    public record DemandeReservationVue(
            @NotBlank(message = "l'offre est obligatoire") String offreId,
            @NotNull(message = "la date d'arrivée est obligatoire") LocalDate arrivee,
            @NotNull(message = "la date de départ est obligatoire") LocalDate depart,
            @NotNull(message = "le nombre de personnes est obligatoire")
            @Min(value = 1, message = "au moins une personne") Integer personnes,
            @NotNull(message = "le client est obligatoire") @Valid ClientVue client) {
    }

    public record ModificationVue(@Min(value = 1, message = "au moins une personne") Integer personnes,
                                  @Valid ClientVue client) {
    }

    public record ReservationVue(String reference, String statut, String offreId, String hotel, String arrivee,
                                 String depart, int personnes, ClientVue client, String prixTotal, String devise,
                                 Map<String, String> liens) {

        public static ReservationVue depuis(ReservationAgence r, String self, String offre) {
            return new ReservationVue(r.reference().toString(), r.statut(), r.offreId().toString(),
                    r.reference().hotel(), r.arrivee().toString(), r.depart().toString(), r.personnes(),
                    new ClientVue(r.nom(), r.prenom()), montant(r.prixTotal()), DEVISE,
                    Map.of("self", self, "offre", offre));
        }
    }

    /** Montants publiés en chaînes décimales à deux chiffres, comme l'hôtel : pas d'arrondi binaire. */
    static String montant(BigDecimal prix) {
        return prix == null ? null : prix.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}
