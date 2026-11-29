package fr.umontpellier.hai704i.agence.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.HashSet;
import java.util.List;

/**
 * Tout ce qui distingue deux agences est ici, et se règle à l'exécution
 * ({@code --agence.marge=0.25}, variables d'environnement, fichier externe) :
 * ajouter ou retirer un hôtel ne demande aucune recompilation.
 *
 * <pre>
 * agence.id=atlas
 * agence.marge=0.10
 * agence.secret-hotel=${SECRET_HOTEL:demo-atlas}
 * agence.hotels[0].id=peyrou
 * agence.hotels[0].url=http://localhost:8101
 * agence.hotels[1].secret=...   # facultatif : secret propre à un hôtel
 * </pre>
 */
@ConfigurationProperties("agence")
public record ProprietesAgence(
        @DefaultValue("atlas") String id,
        @DefaultValue("Agence") String nom,
        @DefaultValue("0.10") BigDecimal marge,
        String secretHotel,
        @DefaultValue Delais delais,
        @DefaultValue Pagination pagination,
        @DefaultValue("8") int appelsSimultanes,
        List<Hotel> hotels) {

    public ProprietesAgence {
        hotels = hotels == null ? List.of() : List.copyOf(hotels);
        var vus = new HashSet<String>();
        for (Hotel hotel : hotels) {
            if (!vus.add(hotel.id())) {
                throw new IllegalArgumentException("agence.hotels : identifiant en double « " + hotel.id() + " »");
            }
            if (hotel.secret() == null && (secretHotel == null || secretHotel.isBlank())) {
                throw new IllegalArgumentException("Aucun secret pour l'hôtel « " + hotel.id()
                        + " » : renseignez agence.secret-hotel ou agence.hotels[i].secret");
            }
        }
        if (appelsSimultanes < 1) {
            throw new IllegalArgumentException("agence.appels-simultanes doit être au moins 1");
        }
    }

    /** Le secret à présenter à cet hôtel : le sien s'il est configuré, sinon celui de l'agence. */
    public String secretPour(Hotel hotel) {
        return hotel.secret() != null && !hotel.secret().isBlank() ? hotel.secret() : secretHotel;
    }

    public record Hotel(String id, String url, String secret) {
        public Hotel {
            if (id == null || id.isBlank() || id.indexOf(':') >= 0) {
                throw new IllegalArgumentException("agence.hotels[].id est obligatoire et ne contient pas « : »");
            }
            if (url == null || url.isBlank()) {
                throw new IllegalArgumentException("agence.hotels[].url est obligatoire pour « " + id + " »");
            }
        }

        /** Le secret n'apparaît jamais dans une trace. */
        @Override
        public String toString() {
            return "Hotel[id=" + id + ", url=" + url + "]";
        }
    }

    /**
     * Délais d'attente vers les hôtels. Ils bornent la durée d'une recherche :
     * les hôtels étant interrogés en parallèle, une recherche dure au plus
     * environ {@code connexion + lecture} par page lue, quel que soit le nombre d'hôtels.
     */
    public record Delais(@DefaultValue("1s") Duration connexion, @DefaultValue("2s") Duration lecture) {
    }

    public record Pagination(@DefaultValue("50") int taille, @DefaultValue("5") int pagesMax) {
    }

    @Override
    public String toString() {
        return "ProprietesAgence[id=" + id + ", marge=" + marge + ", hotels=" + hotels + "]";
    }
}
