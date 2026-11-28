package fr.umontpellier.hai704i.hotel.api.vue;

import fr.umontpellier.hai704i.hotel.domaine.ClientReservation;
import fr.umontpellier.hai704i.hotel.domaine.DemandeReservation;
import fr.umontpellier.hai704i.hotel.domaine.PeriodeSejour;
import fr.umontpellier.hai704i.hotel.domaine.RefusReservation;
import tools.jackson.databind.JsonNode;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Set;

public final class DemandesReservation {

    private DemandesReservation() {
    }

    public static DemandeReservation lireCreation(JsonNode corps) {
        verifierObjet(corps, "La demande", Set.of("offreId", "arrivee", "depart", "personnes", "client"));
        return new DemandeReservation(texte(corps, "offreId"),
                new PeriodeSejour(date(corps, "arrivee"), date(corps, "depart")),
                entier(corps, "personnes"), client(corps.get("client")));
    }

    public static Modification lireModification(JsonNode corps) {
        verifierObjet(corps, "La modification", Set.of("personnes", "client"));
        if (corps.isEmpty()) {
            throw RefusReservation.invalide("La modification doit indiquer le client ou le nombre de personnes.");
        }
        return new Modification(corps.has("client") ? client(corps.get("client")) : null,
                corps.has("personnes") ? entier(corps, "personnes") : null);
    }

    private static ClientReservation client(JsonNode client) {
        verifierObjet(client, "Le client", Set.of("nom", "prenom"));
        return new ClientReservation(texte(client, "nom"), texte(client, "prenom"));
    }

    private static void verifierObjet(JsonNode objet, String nom, Set<String> champs) {
        if (objet == null || !objet.isObject()) {
            throw RefusReservation.invalide(nom + " doit être un objet JSON.");
        }
        for (String champ : objet.propertyNames()) {
            if (!champs.contains(champ)) {
                throw RefusReservation.invalide("Le champ « " + champ + " » n'est pas autorisé.");
            }
        }
    }

    private static String texte(JsonNode objet, String champ) {
        JsonNode valeur = objet.get(champ);
        if (valeur == null || !valeur.isTextual() || valeur.stringValue().isBlank()) {
            throw RefusReservation.invalide("Le champ « " + champ + " » doit être un texte non vide.");
        }
        return valeur.stringValue().strip();
    }

    private static int entier(JsonNode objet, String champ) {
        JsonNode valeur = objet.get(champ);
        if (valeur == null || !valeur.isIntegralNumber() || !valeur.canConvertToInt()) {
            throw RefusReservation.invalide("Le champ « " + champ + " » doit être un entier.");
        }
        return valeur.intValue();
    }

    private static LocalDate date(JsonNode objet, String champ) {
        try {
            return LocalDate.parse(texte(objet, champ));
        } catch (DateTimeParseException e) {
            throw RefusReservation.invalide("Le champ « " + champ + " » doit être une date ISO (AAAA-MM-JJ).");
        }
    }

    public record Modification(ClientReservation client, Integer personnes) {
    }
}
