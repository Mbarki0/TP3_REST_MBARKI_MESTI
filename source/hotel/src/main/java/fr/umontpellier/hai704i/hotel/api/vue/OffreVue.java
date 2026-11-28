package fr.umontpellier.hai704i.hotel.api.vue;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.Map;

public record OffreVue(String id, HotelVue hotel, String chambre, int capacite,
                       String prixParNuit, @JsonInclude(JsonInclude.Include.NON_NULL) String prixTotal,
                       String devise, Map<String, String> liens) {

    public record HotelVue(String id, String nom, String ville, int etoiles) {
    }
}
