package fr.umontpellier.hai704i.hotel.api.vue;

import fr.umontpellier.hai704i.hotel.domaine.Reservation;

import java.math.RoundingMode;
import java.util.Map;

public record ReservationVue(String reference, String statut, String offreId, String arrivee, String depart,
                              int personnes, ClientVue client, String prixTotal, String devise,
                              Map<String, String> liens) {

    public static ReservationVue depuis(Reservation r, String self, String offre) {
        return new ReservationVue(r.reference(), r.statut().name(), r.offreId(),
                r.periode().arrivee().toString(), r.periode().depart().toString(), r.personnes(),
                new ClientVue(r.client().nom(), r.client().prenom()),
                r.prixTotal().setScale(2, RoundingMode.HALF_UP).toPlainString(),
                "EUR", Map.of("self", self, "offre", offre));
    }

    public record ClientVue(String nom, String prenom) {
    }
}
