package fr.umontpellier.hai704i.comparateur.client.dto;

import java.util.List;
import java.util.Map;

/** Les représentations de l'API agence, telles que le comparateur les lit. */
public final class AgenceDto {

    private AgenceDto() {
    }

    public record Page(String agence, List<Offre> elements, int total, boolean partiel, List<Incident> incidents,
                       Map<String, String> liens) {
    }

    public record Offre(String id, Hotel hotel, String chambre, int capacite, String prixParNuit, String prixTotal,
                        String devise, Map<String, String> liens) {
    }

    public record Hotel(String id, String nom, String ville, int etoiles) {
    }

    public record Incident(String fournisseur, String cause, String detail) {
    }

    public record Personne(String nom, String prenom) {
    }

    public record DemandeReservation(String offreId, String arrivee, String depart, int personnes, Personne client) {
    }

    public record Modification(Integer personnes) {
    }

    public record Reservation(String reference, String statut, String offreId, String hotel, String arrivee,
                              String depart, int personnes, Personne client, String prixTotal, String devise,
                              Map<String, String> liens) {
    }

    /** Un corps problem+json de l'agence ; {@code incidents} est présent sur ses 502/504. */
    public record Probleme(String type, String title, Integer status, String detail, List<Incident> incidents) {
    }
}
