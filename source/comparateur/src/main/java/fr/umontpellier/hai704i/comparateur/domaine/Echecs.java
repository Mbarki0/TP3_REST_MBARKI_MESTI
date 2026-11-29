package fr.umontpellier.hai704i.comparateur.domaine;

import java.util.List;

/**
 * Les deux familles d'échec que le comparateur distingue, comme l'agence le fait
 * pour les hôtels : un REFUS (l'agence a répondu non, pour une raison métier) et
 * une INDISPONIBILITÉ (pas de décision : l'agence ou son hôtel n'a pas pu répondre).
 */
public final class Echecs {

    private Echecs() {
    }

    public enum Motif {
        OFFRE_INCONNUE,
        OFFRE_DEJA_PRISE,
        DEMANDE_INVALIDE,
        CLE_REUTILISEE,
        RESERVATION_INCONNUE,
        VERSION_PERIMEE,
        RESERVATION_ANNULEE
    }

    /** L'agence a répondu et refuse. Le message est celui de l'agence (ou de l'hôtel, relayé). */
    public static class Refus extends RuntimeException {
        private final Motif motif;

        public Refus(Motif motif, String detail) {
            super(detail);
            this.motif = motif;
        }

        public Motif motif() {
            return motif;
        }
    }

    public enum Cause {
        /** Personne n'écoute à l'adresse de l'agence. */
        AGENCE_INJOIGNABLE,
        /** L'agence n'a pas répondu dans le délai du comparateur. */
        AGENCE_DELAI,
        /** L'agence a répondu 500 : défaillance de l'agence elle-même. */
        AGENCE_ERREUR,
        /** L'agence a répondu 502 : son ou ses hôtels sont indisponibles. */
        HOTEL_INDISPONIBLE,
        /** L'agence a répondu 504 : son ou ses hôtels n'ont pas répondu à temps. */
        HOTEL_DELAI,
        /** L'hôtel a refusé le secret de l'agence : configuration de l'agence à corriger. */
        AGENCE_NON_AUTORISEE,
        /** Réponse reçue mais inexploitable. */
        REPONSE_INVALIDE;

        /**
         * Réémettre la même demande a-t-il un sens ? Après un délai dépassé, on ne sait pas
         * si la réservation a été créée : réessayer AVEC LA MÊME CLÉ est sûr, l'hôtel
         * reconnaîtra la demande. Après un refus d'identifiants, réessayer ne changera rien.
         */
        public boolean peutReessayer() {
            return this != AGENCE_NON_AUTORISEE && this != REPONSE_INVALIDE;
        }
    }

    /** Pas de décision de l'agence. Porte les incidents détaillés quand l'agence en a fourni. */
    public static class Indisponibilite extends RuntimeException {
        private final String agence;
        private final Cause cause;
        private final transient List<Modele.Incident> details;

        public Indisponibilite(String agence, Cause cause, String detail, List<Modele.Incident> details,
                               Throwable origine) {
            super(detail, origine);
            this.agence = agence;
            this.cause = cause;
            this.details = List.copyOf(details);
        }

        public String agence() {
            return agence;
        }

        public Cause cause() {
            return cause;
        }

        /** Les incidents d'hôtels détaillés par l'agence (502/504), sinon vide. */
        public List<Modele.Incident> details() {
            return details;
        }
    }
}
