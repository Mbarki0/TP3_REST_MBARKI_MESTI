package fr.umontpellier.hai704i.comparateur.domaine;

import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Qui décide de la clé d'idempotence ? Le comparateur, parce que c'est lui qui sait
 * si l'utilisateur RÉESSAIE la même intention ou en exprime une NOUVELLE.
 *
 * <ul>
 *   <li>même intention (même agence, même offre, mêmes dates, mêmes personnes, même
 *       client) que la dernière → MÊME clé : si la première réponse a été perdue, l'hôtel
 *       reconnaît la demande et ne réserve pas deux fois ;</li>
 *   <li>intention différente → nouvelle clé.</li>
 * </ul>
 *
 * <p>Une fois la réservation confirmée, l'intention est conservée : la renvoyer
 * (démonstration du rejeu) réutilise la clé et ne crée rien. Elle est oubliée dès
 * qu'une autre intention est exprimée.
 */
public final class IntentionsReservation {

    /** Ce qui définit « la même demande ». */
    public record Intention(String agence, String offreId, java.time.LocalDate arrivee, java.time.LocalDate depart,
                            int personnes, String nom, String prenom) {
    }

    private final Supplier<String> generateur;
    private Intention derniere;
    private String cle;

    public IntentionsReservation() {
        this(() -> UUID.randomUUID().toString());
    }

    public IntentionsReservation(Supplier<String> generateur) {
        this.generateur = generateur;
    }

    public synchronized String clePour(Intention intention) {
        Objects.requireNonNull(intention);
        if (!intention.equals(derniere)) {
            derniere = intention;
            cle = generateur.get();
        }
        return cle;
    }

    /** La dernière intention, pour la réémettre telle quelle ; {@code null} s'il n'y en a pas. */
    public synchronized Intention derniere() {
        return derniere;
    }
}
