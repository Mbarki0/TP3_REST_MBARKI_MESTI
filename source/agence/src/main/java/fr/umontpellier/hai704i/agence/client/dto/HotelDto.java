package fr.umontpellier.hai704i.agence.client.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;
import java.util.Map;

/**
 * Les représentations de l'API hôtel, telles que l'agence les lit.
 *
 * <p>Ce sont les DTO de TRANSPORT de l'agence : ils recopient le contrat HTTP,
 * pas les classes du projet hotel (qui ne sont pas visibles ici, et ne doivent
 * pas l'être). Les montants arrivent en chaînes décimales (« 240.00 ») et sont
 * convertis en {@code BigDecimal} par le client.
 */
public final class HotelDto {

    private HotelDto() {
    }

    public record Page(List<Offre> elements, int page, int taille, int total, Map<String, String> liens) {
    }

    public record Offre(String id, Hotel hotel, String chambre, int capacite, String prixParNuit,
                        String prixTotal, String devise, Map<String, String> liens) {
    }

    public record Hotel(String id, String nom, String ville, int etoiles) {
    }

    public record Personne(String nom, String prenom) {
    }

    /** Corps de {@code POST /api/v1/reservations} côté hôtel. */
    public record DemandeReservation(String offreId, String arrivee, String depart, int personnes,
                                     Personne client) {
    }

    /**
     * Corps de {@code PATCH /api/v1/reservations/{ref}}. Les champs nuls ne sont PAS
     * envoyés : l'hôtel traite un champ absent comme « inchangé », mais refuserait
     * (422) un {@code "client": null}.
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Modification(Integer personnes, Personne client) {
    }

    public record Reservation(String reference, String statut, String offreId, String arrivee, String depart,
                              int personnes, Personne client, String prixTotal, String devise,
                              Map<String, String> liens) {
    }
}
