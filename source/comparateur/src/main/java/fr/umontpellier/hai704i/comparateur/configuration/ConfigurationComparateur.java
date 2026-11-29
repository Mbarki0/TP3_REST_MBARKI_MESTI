package fr.umontpellier.hai704i.comparateur.configuration;

import fr.umontpellier.hai704i.comparateur.client.ClientAgence;
import fr.umontpellier.hai704i.comparateur.domaine.Agence;
import fr.umontpellier.hai704i.comparateur.domaine.Comparateur;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/** L'assemblage du comparateur : une instance de {@link ClientAgence} par agence configurée. */
@Configuration
@EnableConfigurationProperties(ConfigurationComparateur.Proprietes.class)
public class ConfigurationComparateur {

    /**
     * <pre>
     * comparateur.agences[0].id=atlas
     * comparateur.agences[0].url=http://localhost:8201
     * comparateur.delais.lecture=5s
     * </pre>
     */
    @ConfigurationProperties("comparateur")
    public record Proprietes(List<AgenceConfiguree> agences, @DefaultValue Delais delais) {
        public Proprietes {
            agences = agences == null ? List.of() : List.copyOf(agences);
        }
    }

    public record AgenceConfiguree(String id, String url) {
        public AgenceConfiguree {
            if (id == null || id.isBlank() || id.indexOf(':') >= 0 || url == null || url.isBlank()) {
                throw new IllegalArgumentException("comparateur.agences[] : id (sans « : ») et url obligatoires");
            }
        }
    }

    public record Delais(@DefaultValue("1s") Duration connexion, @DefaultValue("5s") Duration lecture) {
    }

    @Bean(destroyMethod = "shutdownNow")
    ExecutorService executeurAppelsAgences(Proprietes proprietes) {
        var numero = new AtomicInteger();
        return Executors.newFixedThreadPool(Math.max(1, proprietes.agences().size()), tache -> {
            Thread fil = new Thread(tache, "appel-agence-" + numero.incrementAndGet());
            fil.setDaemon(true);
            return fil;
        });
    }

    @Bean
    Comparateur comparateur(Proprietes proprietes, RestClient.Builder builder, ExecutorService executeurAppelsAgences) {
        List<Agence> agences = proprietes.agences().stream()
                .<Agence>map(a -> new ClientAgence(a.id(), a.url(), builder,
                        proprietes.delais().connexion(), proprietes.delais().lecture()))
                .toList();
        return new Comparateur(agences, executeurAppelsAgences);
    }
}
