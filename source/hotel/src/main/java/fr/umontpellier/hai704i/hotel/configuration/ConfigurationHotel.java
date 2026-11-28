package fr.umontpellier.hai704i.hotel.configuration;

import fr.umontpellier.hai704i.hotel.depot.DepotReservations;
import fr.umontpellier.hai704i.hotel.depot.memoire.DepotReservationsMemoire;
import fr.umontpellier.hai704i.hotel.domaine.CatalogueOffres;
import fr.umontpellier.hai704i.hotel.domaine.IdentiteHotel;
import fr.umontpellier.hai704i.hotel.domaine.Offre;
import fr.umontpellier.hai704i.hotel.service.ServiceReservations;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

import java.math.BigDecimal;
import java.util.List;

@Configuration
@EnableConfigurationProperties(ConfigurationAgences.class)
public class ConfigurationHotel {

    @Bean
    IdentiteHotel identiteHotel(@Value("${hotel.id}") String id,
                                @Value("${hotel.nom}") String nom,
                                @Value("${hotel.ville}") String ville,
                                @Value("${hotel.etoiles}") int etoiles) {
        return new IdentiteHotel(id, nom, ville, etoiles);
    }

    @Bean
    CatalogueOffres catalogueOffres(IdentiteHotel hotel) {
        return new CatalogueOffres(hotel.ville(), List.of(
                new Offre("1", "Simple", 1, new BigDecimal("90.00")),
                new Offre("7", "Double vue jardin", 2, new BigDecimal("120.00"))
        ));
    }

    @Bean
    @Profile("memoire")
    DepotReservations depotReservations() {
        return new DepotReservationsMemoire();
    }

    @Bean
    ServiceReservations serviceReservations(CatalogueOffres catalogue, DepotReservations depot) {
        return new ServiceReservations(catalogue, depot);
    }
}
