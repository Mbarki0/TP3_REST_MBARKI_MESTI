package fr.umontpellier.hai704i.agence.configuration;

import fr.umontpellier.hai704i.agence.client.ClientHotel;
import fr.umontpellier.hai704i.agence.domaine.FournisseurHotel;
import fr.umontpellier.hai704i.agence.domaine.Marge;
import fr.umontpellier.hai704i.agence.domaine.ServiceAgence;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * L'assemblage : c'est ici, et seulement ici, que le métier rencontre le transport.
 */
@Configuration
@EnableConfigurationProperties(ProprietesAgence.class)
public class ConfigurationAgence {

    private static final Logger JOURNAL = LoggerFactory.getLogger(ConfigurationAgence.class);

    /** Un client HTTP par hôtel configuré, chacun avec son adresse, son secret et les délais. */
    private static List<FournisseurHotel> fournisseurs(ProprietesAgence proprietes, RestClient.Builder builder) {
        List<FournisseurHotel> hotels = proprietes.hotels().stream()
                .<FournisseurHotel>map(hotel -> new ClientHotel(hotel.id(), hotel.url(), proprietes.secretPour(hotel),
                        builder, proprietes.delais().connexion(), proprietes.delais().lecture(),
                        proprietes.pagination().taille(), proprietes.pagination().pagesMax()))
                .toList();
        JOURNAL.info("Agence {} : marge {}, hôtels {}, délais connexion {} / lecture {}", proprietes.id(),
                proprietes.marge(), proprietes.hotels(), proprietes.delais().connexion(),
                proprietes.delais().lecture());
        return hotels;
    }

    /**
     * Les fils qui interrogent les hôtels en parallèle. Des fils démons, et un arrêt
     * propre à la fermeture du contexte (destroyMethod).
     */
    @Bean(destroyMethod = "shutdownNow")
    ExecutorService executeurAppelsHotels(ProprietesAgence proprietes) {
        var numero = new AtomicInteger();
        return Executors.newFixedThreadPool(proprietes.appelsSimultanes(), tache -> {
            Thread fil = new Thread(tache, "appel-hotel-" + numero.incrementAndGet());
            fil.setDaemon(true);
            return fil;
        });
    }

    /** {@code RestClient.Builder} est injecté (Spring Boot le fournit), jamais instancié avec new. */
    @Bean
    ServiceAgence serviceAgence(ProprietesAgence proprietes, RestClient.Builder builder,
                                ExecutorService executeurAppelsHotels) {
        return new ServiceAgence(fournisseurs(proprietes, builder), new Marge(proprietes.marge()),
                executeurAppelsHotels);
    }
}
