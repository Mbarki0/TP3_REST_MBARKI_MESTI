package fr.umontpellier.hai704i.comparateur.console;

import fr.umontpellier.hai704i.comparateur.domaine.Comparateur;
import fr.umontpellier.hai704i.comparateur.domaine.IntentionsReservation;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.Charset;

/** Branche la console sur l'entrée et la sortie standard une fois l'application démarrée. */
@Component
@ConditionalOnProperty(name = "comparateur.console.active", havingValue = "true", matchIfMissing = true)
class LanceurConsole implements ApplicationRunner {

    private final Comparateur comparateur;

    LanceurConsole(Comparateur comparateur) {
        this.comparateur = comparateur;
    }

    @Override
    public void run(ApplicationArguments args) {
        // Le jeu de caractères de la console (UTF-8 sous Linux/macOS, souvent autre sous Windows).
        Charset jeu = System.console() != null ? System.console().charset() : Charset.defaultCharset();
        var entree = new BufferedReader(new InputStreamReader(System.in, jeu));
        var sortie = new PrintStream(System.out, true, jeu);
        new Console(comparateur, new IntentionsReservation(), entree, sortie).executer();
    }
}
