package fr.umontpellier.hai704i.hotel.depot.memoire;

import fr.umontpellier.hai704i.hotel.depot.DepotReservations;
import fr.umontpellier.hai704i.hotel.domaine.DemandeReservation;
import fr.umontpellier.hai704i.hotel.domaine.Reservation;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class DepotReservationsMemoire implements DepotReservations {

    private final Map<String, Reservation> reservations = new HashMap<>();
    private final Map<CleAgence, Rejeu> rejeux = new HashMap<>();

    @Override
    public Optional<Reservation> trouver(String reference) {
        return Optional.ofNullable(reservations.get(reference));
    }

    @Override
    public Optional<Rejeu> trouverRejeu(String agence, String cle) {
        return Optional.ofNullable(rejeux.get(new CleAgence(agence, cle)));
    }

    @Override
    public List<Reservation> parOffre(String offreId) {
        return reservations.values().stream().filter(r -> r.offreId().equals(offreId)).toList();
    }

    @Override
    public void ajouter(Reservation reservation, String cle, DemandeReservation demande) {
        reservations.put(reservation.reference(), reservation);
        rejeux.put(new CleAgence(reservation.agence(), cle), new Rejeu(reservation.reference(), demande));
    }

    @Override
    public void mettreAJour(Reservation reservation) {
        reservations.put(reservation.reference(), reservation);
    }

    private record CleAgence(String agence, String cle) {
    }
}
