package fr.umontpellier.hai704i.comparateur;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Comparateur : application NON web, dont l'interface est une CLI interactive.
 *
 * <p>Quand l'utilisateur quitte la console, {@code run} rend la main ; on ferme
 * alors le contexte proprement (fils d'appel, clients HTTP). Pas de
 * {@code System.exit} au fond d'un bean.
 */
@SpringBootApplication
public class ComparateurApplication {

    public static void main(String[] args) {
        SpringApplication.exit(SpringApplication.run(ComparateurApplication.class, args));
    }
}
