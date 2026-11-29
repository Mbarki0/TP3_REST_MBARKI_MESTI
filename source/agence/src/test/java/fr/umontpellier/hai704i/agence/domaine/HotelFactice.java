package fr.umontpellier.hai704i.agence.domaine;

import fr.umontpellier.hai704i.agence.domaine.Reservations.CreationHotel;
import fr.umontpellier.hai704i.agence.domaine.Reservations.DemandeHotel;
import fr.umontpellier.hai704i.agence.domaine.Reservations.Modification;
import fr.umontpellier.hai704i.agence.domaine.Reservations.Photo;
import fr.umontpellier.hai704i.agence.domaine.Reservations.ReservationHotel;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Un hôtel factice, en mémoire, sans réseau : il répond, refuse, ou tombe en panne
 * selon ce que le test lui demande.
 */
class HotelFactice implements FournisseurHotel {

    private final String id;
    private final List<OffreHotel> offres = new ArrayList<>();
    private final Map<String, ReservationHotel> parCle = new HashMap<>();
    private CauseIncident panne;
    final List<String> clesRecues = new ArrayList<>();
    final List<DemandeHotel> demandesRecues = new ArrayList<>();

    HotelFactice(String id) {
        this.id = id;
    }

    HotelFactice avec(String offreId, String chambre, String prixParNuit, String prixTotal) {
        offres.add(new OffreHotel(id, offreId, "Hôtel " + id, "Montpellier", 3, chambre, 2,
                new BigDecimal(prixParNuit), prixTotal == null ? null : new BigDecimal(prixTotal)));
        return this;
    }

    HotelFactice enPanne(CauseIncident cause) {
        this.panne = cause;
        return this;
    }

    @Override
    public String id() {
        return id;
    }

    private void verifierPanne() {
        if (panne != null) {
            throw new FournisseurIndisponible(new Incident(id, panne, "panne simulée " + panne), null);
        }
    }

    @Override
    public List<OffreHotel> rechercher(CriteresRecherche criteres) {
        verifierPanne();
        return List.copyOf(offres);
    }

    @Override
    public Optional<OffreHotel> consulter(String offreId) {
        verifierPanne();
        return offres.stream().filter(o -> o.offreId().equals(offreId)).findFirst();
    }

    @Override
    public Optional<Photo> photo(String offreId) {
        return consulter(offreId).map(o -> new Photo(new byte[]{1, 2, 3}, "image/jpeg", "\"p\""));
    }

    @Override
    public CreationHotel reserver(DemandeHotel demande, String cle) {
        verifierPanne();
        clesRecues.add(cle);
        demandesRecues.add(demande);
        OffreHotel offre = consulter(demande.offreId())
                .orElseThrow(() -> new RefusMetier(MotifRefus.OFFRE_INCONNUE, "offre inconnue"));
        ReservationHotel deja = parCle.get(cle);
        if (deja != null) {
            return new CreationHotel(deja, true, "http://hotel/r/" + deja.reference());
        }
        boolean prise = parCle.values().stream().anyMatch(r -> r.offreId().equals(demande.offreId()));
        if (prise) {
            throw new RefusMetier(MotifRefus.OFFRE_DEJA_PRISE, "chambre prise");
        }
        var reservation = new ReservationHotel("R-" + (parCle.size() + 1), "CONFIRMEE", offre.offreId(),
                demande.arrivee(), demande.depart(), demande.personnes(), demande.nom(), demande.prenom(),
                offre.prixTotal(), "\"1\"");
        parCle.put(cle, reservation);
        return new CreationHotel(reservation, false, "http://hotel/r/" + reservation.reference());
    }

    @Override
    public ReservationHotel consulterReservation(String reference) {
        verifierPanne();
        return parCle.values().stream().filter(r -> r.reference().equals(reference)).findFirst()
                .orElseThrow(() -> new RefusMetier(MotifRefus.RESERVATION_INCONNUE, "inconnue"));
    }

    @Override
    public ReservationHotel modifierReservation(String reference, Modification modification, String version) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void annulerReservation(String reference) {
        consulterReservation(reference);
    }
}
