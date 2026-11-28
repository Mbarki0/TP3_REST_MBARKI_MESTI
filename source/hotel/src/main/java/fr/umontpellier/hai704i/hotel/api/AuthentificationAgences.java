package fr.umontpellier.hai704i.hotel.api;

import fr.umontpellier.hai704i.hotel.configuration.ConfigurationAgences;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

@Component
public final class AuthentificationAgences {

    private static final String PREFIXE = "Bearer ";
    private final ConfigurationAgences configuration;

    public AuthentificationAgences(ConfigurationAgences configuration) {
        this.configuration = configuration;
    }

    public String verifier(String autorisation) {
        if (autorisation == null || !autorisation.regionMatches(true, 0, PREFIXE, 0, PREFIXE.length())) {
            throw new SecretInvalide();
        }

        byte[] fourni = autorisation.substring(PREFIXE.length()).strip().getBytes(StandardCharsets.UTF_8);
        return configuration.agences().stream()
                .filter(agence -> MessageDigest.isEqual(agence.secret().getBytes(StandardCharsets.UTF_8), fourni))
                .map(ConfigurationAgences.Agence::id)
                .findFirst()
                .orElseThrow(SecretInvalide::new);
    }

    public static final class SecretInvalide extends RuntimeException {
    }
}
