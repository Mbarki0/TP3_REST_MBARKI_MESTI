package fr.umontpellier.hai704i.agence.domaine;

import java.time.LocalDate;

/**
 * Critères d'une recherche d'offres, validés AVANT d'interroger les hôtels.
 *
 * <p>Les règles reprennent celles du contrat hôtel : les dates vont par paire,
 * le départ suit l'arrivée, le nombre de personnes est positif. Les vérifier
 * ici évite d'envoyer aux hôtels une demande qu'ils refuseraient tous, et
 * permet à l'agence de répondre elle-même 422 au lieu de transformer trois
 * refus identiques en trois « incidents ».
 */
public record CriteresRecherche(String ville, LocalDate arrivee, LocalDate depart, Integer personnes) {

    public CriteresRecherche {
        ville = (ville == null || ville.isBlank()) ? null : ville.strip();
        if ((arrivee == null) != (depart == null)) {
            throw new CriteresInvalides("L'arrivée et le départ doivent être fournis ensemble.");
        }
        if (arrivee != null && !arrivee.isBefore(depart)) {
            throw new CriteresInvalides("Le départ doit être postérieur à l'arrivée.");
        }
        if (personnes != null && personnes < 1) {
            throw new CriteresInvalides("Le nombre de personnes doit être strictement positif.");
        }
    }

    public boolean estDatee() {
        return arrivee != null;
    }

    /** Critères refusés par l'agence elle-même, sans appel aux hôtels. */
    public static final class CriteresInvalides extends RuntimeException {
        public CriteresInvalides(String message) {
            super(message);
        }
    }
}
