package fr.umontpellier.hai704i.hotel.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties("hotel")
public record ConfigurationAgences(List<Agence> agences) {

    public ConfigurationAgences {
        agences = agences == null ? List.of() : List.copyOf(agences);
        if (agences.stream().map(Agence::id).distinct().count() != agences.size()
                || agences.stream().map(Agence::secret).distinct().count() != agences.size()) {
            throw new IllegalArgumentException("Chaque agence doit avoir un identifiant et un secret distincts.");
        }
    }

    public record Agence(String id, String secret) {
        public Agence {
            if (id == null || id.isBlank() || secret == null || secret.isBlank()) {
                throw new IllegalArgumentException("La configuration des agences doit fournir leurs identifiants et secrets.");
            }
        }
    }
}
