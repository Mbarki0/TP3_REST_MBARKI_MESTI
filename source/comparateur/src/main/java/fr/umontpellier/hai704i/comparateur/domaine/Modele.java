package fr.umontpellier.hai704i.comparateur.domaine;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Les types du comparateur. Ils ne doivent rien aux projets agence et hotel :
 * ils décrivent ce que le comparateur LIT dans l'API des agences.
 */
public final class Modele {

    private Modele() {
    }

    /** Critères saisis par l'utilisateur. Le comparateur classe par prix du séjour : les dates sont exigées. */
    public record Criteres(String ville, LocalDate arrivee, LocalDate depart, int personnes) {

        public Criteres {
            ville = ville == null || ville.isBlank() ? null : ville.strip();
            if (arrivee == null || depart == null) {
                throw new IllegalArgumentException("Les dates d'arrivée et de départ sont obligatoires.");
            }
            if (!arrivee.isBefore(depart)) {
                throw new IllegalArgumentException("Le départ doit être postérieur à l'arrivée.");
            }
            if (personnes < 1) {
                throw new IllegalArgumentException("Il faut au moins une personne.");
            }
        }
    }

    /** Une offre publiée par une agence : identifiant de l'agence (ex. {@code peyrou:7}), prix de l'agence. */
    public record Offre(String agence, String id, String hotelId, String hotelNom, String ville, int etoiles,
                        String chambre, int capacite, BigDecimal prixParNuit, BigDecimal prixTotal) {
    }

    /**
     * Un échec nommé. {@code hotel} est renseigné quand l'agence a répondu mais signalé
     * qu'un de SES hôtels a échoué ; il est nul quand c'est l'agence elle-même qui a échoué.
     */
    public record Incident(String agence, String hotel, String cause, String detail) {

        public String source() {
            return hotel == null ? "agence " + agence : "agence " + agence + " → hôtel " + hotel;
        }
    }

    public record DemandeReservation(String offreId, LocalDate arrivee, LocalDate depart, int personnes,
                                     String nom, String prenom) {
    }

    /**
     * Une réservation lue chez une agence.
     *
     * @param reference la référence de l'agence (ex. {@code peyrou:R-…})
     * @param version   jeton de version (ETag) à présenter pour modifier
     */
    public record Reservation(String agence, String reference, String statut, String offreId, String hotel,
                              LocalDate arrivee, LocalDate depart, int personnes, String nom, String prenom,
                              BigDecimal prixTotal, String version) {

        /** La référence à donner à l'utilisateur : elle désigne aussi l'agence. */
        public ReferenceComparateur referenceComplete() {
            return new ReferenceComparateur(agence, reference);
        }
    }

    /** @param rejeu vrai si la réservation existait déjà pour cette clé : rien n'a été créé */
    public record ReservationObtenue(Reservation reservation, boolean rejeu) {
    }
}
