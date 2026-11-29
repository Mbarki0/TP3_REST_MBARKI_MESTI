package fr.umontpellier.hai704i.hotel.configuration;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Générateur de pannes pour la démonstration A6 (contrat v0.1), INACTIF par défaut.
 *
 * <ul>
 *   <li>{@code --hotel.latence-ms=5000} : chaque appel à l'API attend avant d'être
 *       traité. Au-delà du délai de lecture de l'agence, l'hôtel est « lent ».</li>
 *   <li>{@code --hotel.panne-500=true} : chaque appel à l'API répond {@code 500}
 *       en problem+json, pour montrer que l'agence le traite comme un incident
 *       du fournisseur.</li>
 * </ul>
 *
 * <p>L'attente est faite côté SERVEUR, délibérément, pour simuler un fournisseur
 * lent ; la règle « pas de Thread.sleep » vise un client qui attendrait un serveur.
 * Ce filtre ne touche ni au métier, ni aux contrôleurs, ni au dépôt.
 */
@Component
public class InjectionPannes extends OncePerRequestFilter {

    private static final Logger JOURNAL = LoggerFactory.getLogger(InjectionPannes.class);

    private final long latenceMs;
    private final boolean panne500;

    public InjectionPannes(@Value("${hotel.latence-ms:0}") long latenceMs,
                           @Value("${hotel.panne-500:false}") boolean panne500) {
        this.latenceMs = Math.max(0, latenceMs);
        this.panne500 = panne500;
        if (this.latenceMs > 0 || panne500) {
            JOURNAL.warn("Injection de pannes ACTIVE : latence {} ms, panne 500 : {}", this.latenceMs, panne500);
        }
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest requete) {
        return (latenceMs == 0 && !panne500) || !requete.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest requete, HttpServletResponse reponse, FilterChain suite)
            throws ServletException, IOException {
        if (latenceMs > 0) {
            try {
                Thread.sleep(latenceMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
        if (panne500) {
            byte[] corps = ("{\"type\":\"https://hai704i.example/probleme/statut-500\",\"title\":\"Erreur interne\","
                    + "\"status\":500,\"detail\":\"Panne simulée (hotel.panne-500).\",\"instance\":\""
                    + requete.getRequestURI() + "\"}").getBytes(StandardCharsets.UTF_8);
            reponse.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            reponse.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
            reponse.setContentLength(corps.length);
            reponse.getOutputStream().write(corps);
            return;
        }
        suite.doFilter(requete, reponse);
    }
}
