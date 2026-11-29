package fr.umontpellier.hai704i.comparateur.console;

import fr.umontpellier.hai704i.comparateur.domaine.Comparateur;
import fr.umontpellier.hai704i.comparateur.domaine.Echecs.Indisponibilite;
import fr.umontpellier.hai704i.comparateur.domaine.Echecs.Refus;
import fr.umontpellier.hai704i.comparateur.domaine.IntentionsReservation;
import fr.umontpellier.hai704i.comparateur.domaine.IntentionsReservation.Intention;
import fr.umontpellier.hai704i.comparateur.domaine.Modele.Criteres;
import fr.umontpellier.hai704i.comparateur.domaine.Modele.Incident;
import fr.umontpellier.hai704i.comparateur.domaine.Modele.Offre;
import fr.umontpellier.hai704i.comparateur.domaine.Modele.Reservation;
import fr.umontpellier.hai704i.comparateur.domaine.Modele.ReservationObtenue;
import fr.umontpellier.hai704i.comparateur.domaine.ReferenceComparateur;

import java.io.BufferedReader;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * La CLI du comparateur.
 *
 * <p>Elle ne construit aucune URL, ne connaît aucun code de statut et n'importe rien
 * de Spring : elle parle au {@link Comparateur} et reçoit des résultats et des échecs
 * nommés ({@link Refus}, {@link Indisponibilite}). Toute la couche HTTP vit dans
 * {@code client.ClientAgence}.
 */
public final class Console {

    private final Comparateur comparateur;
    private final IntentionsReservation intentions;
    private final Saisie saisie;
    private final PrintStream sortie;

    private List<Offre> derniereRecherche = List.of();
    private Criteres derniersCriteres;
    private final List<ReferenceComparateur> mesReservations = new ArrayList<>();

    public Console(Comparateur comparateur, IntentionsReservation intentions, BufferedReader entree,
                   PrintStream sortie) {
        this.comparateur = comparateur;
        this.intentions = intentions;
        this.saisie = new Saisie(entree, sortie);
        this.sortie = sortie;
    }

    public void executer() {
        sortie.println("=== Comparateur d'offres d'hôtels — HAI704I TP3 ===");
        sortie.println("Agences interrogées : " + String.join(", ", comparateur.agences()));
        sortie.println("(sur un champ obligatoire, une ligne vide ramène au menu)");
        boolean continuer = true;
        while (continuer) {
            sortie.println();
            menu();
            try {
                switch (saisie.ligne("> ")) {
                    case "1" -> rechercher();
                    case "2" -> consulter();
                    case "3" -> reserver();
                    case "4" -> reessayer();
                    case "5" -> retrouver();
                    case "6" -> modifier();
                    case "7" -> annuler();
                    case "0", "q", "quitter" -> continuer = false;
                    case "" -> { }
                    default -> sortie.println("  choix inconnu");
                }
            } catch (Saisie.FinDeSaisie e) {
                continuer = false;
            } catch (Saisie.Abandon e) {
                sortie.println("  (retour au menu)");
            } catch (Refus e) {
                // L'agence (ou son hôtel) a répondu, et refuse : une décision, avec sa raison.
                sortie.println("  REFUS (" + libelle(e.motif().name()) + ") : " + e.getMessage());
            } catch (Indisponibilite e) {
                // Pas de décision : ce n'est pas un refus métier.
                afficher(e);
            } catch (IllegalArgumentException e) {
                sortie.println("  saisie refusée : " + e.getMessage());
            }
        }
        sortie.println("Au revoir.");
    }

    private void menu() {
        sortie.println("1. Rechercher des offres");
        sortie.println("2. Consulter une offre de la dernière recherche");
        sortie.println("3. Réserver une offre de la dernière recherche");
        sortie.println("4. Réessayer la dernière réservation (même intention, même clé)");
        sortie.println("5. Retrouver une réservation");
        sortie.println("6. Modifier le nombre de personnes d'une réservation");
        sortie.println("7. Annuler une réservation");
        sortie.println("0. Quitter");
    }

    // ------------------------------------------------------------------ recherche

    private void rechercher() {
        String ville = saisie.texte("Ville (vide = toutes) : ", null);
        var arrivee = saisie.date("Arrivée (AAAA-MM-JJ) : ");
        var depart = saisie.date("Départ  (AAAA-MM-JJ) : ");
        int personnes = saisie.entier("Personnes [1] : ", 1, 20, 1);
        var criteres = new Criteres(ville, arrivee, depart, personnes);

        Comparateur.Resultat resultat = comparateur.rechercher(criteres);
        derniersCriteres = criteres;
        derniereRecherche = resultat.offres();

        if (resultat.offres().isEmpty()) {
            sortie.println(resultat.aucuneReponse()
                    ? "  Aucune agence n'a pu répondre : aucun résultat exploitable."
                    : "  Aucune offre ne correspond à ces critères.");
        } else {
            sortie.printf("  %d offre(s), classées par prix du séjour (%d nuit(s)) :%n", resultat.offres().size(),
                    java.time.temporal.ChronoUnit.DAYS.between(arrivee, depart));
            sortie.printf("  %3s  %-8s %-14s %-20s %-20s %5s %11s %11s%n",
                    "n°", "agence", "offre", "hôtel", "chambre", "pers.", "prix/nuit", "séjour");
            for (int i = 0; i < resultat.offres().size(); i++) {
                Offre o = resultat.offres().get(i);
                sortie.printf("  %3d  %-8s %-14s %-20s %-20s %5d %11s %11s%n", i + 1, court(o.agence(), 8),
                        court(o.id(), 14), court(o.hotelNom(), 20), court(o.chambre(), 20), o.capacite(),
                        prix(o.prixParNuit()), prix(o.prixTotal()));
            }
        }
        if (!resultat.incidents().isEmpty()) {
            sortie.println("  Résultat PARTIEL — ce qui n'a pas répondu :");
            resultat.incidents().forEach(this::afficher);
        }
    }

    private void consulter() {
        Offre offre = choisirOffre();
        Optional<Offre> fraiche = comparateur.consulter(offre);
        if (fraiche.isEmpty()) {
            sortie.println("  Cette offre n'existe plus chez l'agence " + offre.agence() + ".");
            return;
        }
        Offre o = fraiche.get();
        sortie.println("  Offre " + o.id() + " publiée par l'agence " + o.agence());
        sortie.println("  Hôtel    : " + o.hotelNom() + " (" + o.ville() + ", " + o.etoiles() + " étoiles)");
        sortie.println("  Chambre  : " + o.chambre() + ", jusqu'à " + o.capacite() + " personne(s)");
        sortie.println("  Prix     : " + prix(o.prixParNuit()) + " par nuit chez cette agence"
                + (offre.prixTotal() != null ? ", " + prix(offre.prixTotal()) + " pour le séjour recherché" : ""));
        comparerAilleurs(o);
    }

    /** La même chambre chez les autres agences de la dernière recherche : le prix dépend de l'agence. */
    private void comparerAilleurs(Offre o) {
        derniereRecherche.stream()
                .filter(autre -> autre.id().equals(o.id()) && !autre.agence().equals(o.agence()))
                .forEach(autre -> sortie.println("  Même chambre chez " + autre.agence() + " : "
                        + prix(autre.prixParNuit()) + " par nuit, " + prix(autre.prixTotal()) + " le séjour"));
    }

    // ------------------------------------------------------------------ réservation

    private void reserver() {
        Offre offre = choisirOffre();
        sortie.println("  Réservation de " + offre.id() + " (" + offre.hotelNom() + ") chez " + offre.agence()
                + ", du " + derniersCriteres.arrivee() + " au " + derniersCriteres.depart());
        String nom = saisie.obligatoire("Nom (fictif) : ");
        String prenom = saisie.obligatoire("Prénom (fictif) : ");
        int personnes = saisie.entier("Personnes [" + derniersCriteres.personnes() + "] : ", 1, 20,
                derniersCriteres.personnes());
        var intention = new Intention(offre.agence(), offre.id(), derniersCriteres.arrivee(),
                derniersCriteres.depart(), personnes, nom, prenom);
        envoyer(intention);
    }

    private void reessayer() {
        Intention intention = intentions.derniere();
        if (intention == null) {
            sortie.println("  Aucune demande de réservation à réessayer.");
            return;
        }
        sortie.println("  Nouvel envoi de la même demande (" + intention.offreId() + " chez " + intention.agence()
                + ", " + intention.prenom() + " " + intention.nom() + ")");
        envoyer(intention);
    }

    private void envoyer(Intention intention) {
        String cle = intentions.clePour(intention); // même intention → même clé
        sortie.println("  clé d'idempotence : " + cle);
        try {
            ReservationObtenue obtenue = comparateur.reserver(intention, cle);
            Reservation r = obtenue.reservation();
            if (obtenue.rejeu()) {
                sortie.println("  Demande déjà connue : AUCUNE nouvelle réservation n'a été créée.");
            } else {
                sortie.println("  Réservation confirmée.");
            }
            afficher(r);
            if (!mesReservations.contains(r.referenceComplete())) {
                mesReservations.add(r.referenceComplete());
            }
        } catch (Indisponibilite e) {
            afficher(e);
            if (e.cause().peutReessayer()) {
                sortie.println("  La réservation a pu être faite ou non. Choisissez 4 pour réessayer :");
                sortie.println("  la même clé sera envoyée, l'hôtel ne réservera pas deux fois.");
            }
        }
    }

    private void retrouver() {
        afficher(comparateur.retrouver(choisirReference()));
    }

    private void modifier() {
        Reservation lue = comparateur.retrouver(choisirReference());
        afficher(lue);
        int personnes = saisie.entier("Nouveau nombre de personnes : ", 1, 20, null);
        // La version lue est présentée à l'agence : si quelqu'un a modifié entre-temps, refus (412).
        Reservation modifiee = comparateur.modifierPersonnes(lue, personnes);
        sortie.println("  Réservation modifiée.");
        afficher(modifiee);
    }

    private void annuler() {
        ReferenceComparateur reference = choisirReference();
        if (!saisie.oui("Annuler " + reference + " ? (o/n) : ")) {
            sortie.println("  Rien n'a été annulé.");
            return;
        }
        comparateur.annuler(reference);
        sortie.println("  Annulation enregistrée (la répéter ne change rien).");
        afficher(comparateur.retrouver(reference));
    }

    // ------------------------------------------------------------------ choix

    private Offre choisirOffre() {
        if (derniereRecherche.isEmpty()) {
            sortie.println("  Faites d'abord une recherche (1) qui rend des offres.");
            throw new Saisie.Abandon();
        }
        int n = saisie.entier("N° de l'offre (1-" + derniereRecherche.size() + ") : ", 1, derniereRecherche.size(), null);
        return derniereRecherche.get(n - 1);
    }

    /** Une réservation de la session par son numéro, ou n'importe quelle référence complète (après redémarrage). */
    private ReferenceComparateur choisirReference() {
        if (!mesReservations.isEmpty()) {
            sortie.println("  Réservations de cette session :");
            for (int i = 0; i < mesReservations.size(); i++) {
                sortie.printf("  %3d  %s%n", i + 1, mesReservations.get(i));
            }
        }
        while (true) {
            String valeur = saisie.obligatoire(mesReservations.isEmpty()
                    ? "Référence (agence:hôtel:réf) : " : "N° ou référence (agence:hôtel:réf) : ");
            if (valeur.matches("\\d+")) {
                int n = Integer.parseInt(valeur);
                if (n >= 1 && n <= mesReservations.size()) {
                    return mesReservations.get(n - 1);
                }
            } else {
                var reference = ReferenceComparateur.lire(valeur);
                if (reference.isPresent()) {
                    return reference.get();
                }
            }
            sortie.println("  référence attendue sous la forme agence:hôtel:réf, par ex. atlas:peyrou:R-…");
        }
    }

    // ------------------------------------------------------------------ affichage

    private void afficher(Reservation r) {
        sortie.println("  Référence : " + r.referenceComplete());
        sortie.println("  Statut    : " + r.statut());
        sortie.println("  Offre     : " + r.offreId() + " (agence " + r.agence() + ")");
        sortie.println("  Séjour    : du " + r.arrivee() + " au " + r.depart() + ", " + r.personnes() + " personne(s)");
        sortie.println("  Client    : " + r.prenom() + " " + r.nom());
        sortie.println("  Prix      : " + prix(r.prixTotal()));
    }

    private void afficher(Incident i) {
        sortie.println("   - " + i.source() + " : " + libelle(i.cause()) + " — " + i.detail());
    }

    private void afficher(Indisponibilite e) {
        sortie.println("  INDISPONIBLE (" + libelle(e.cause().name()) + ") — agence " + e.agence() + " : "
                + e.getMessage());
        e.details().forEach(this::afficher);
    }

    private static String libelle(String code) {
        return code == null ? "?" : code.toLowerCase().replace('_', ' ');
    }

    private static String prix(BigDecimal prix) {
        return prix == null ? "—" : prix.toPlainString() + " €";
    }

    private static String court(String texte, int largeur) {
        if (texte == null) {
            return "";
        }
        return texte.length() <= largeur ? texte : texte.substring(0, largeur - 1) + "…";
    }
}
