package fr.umontpellier.hai704i.comparateur.domaine;

import fr.umontpellier.hai704i.comparateur.domaine.Echecs.Cause;
import fr.umontpellier.hai704i.comparateur.domaine.Echecs.Indisponibilite;
import fr.umontpellier.hai704i.comparateur.domaine.Echecs.Motif;
import fr.umontpellier.hai704i.comparateur.domaine.Echecs.Refus;
import fr.umontpellier.hai704i.comparateur.domaine.Modele.Criteres;
import fr.umontpellier.hai704i.comparateur.domaine.Modele.DemandeReservation;
import fr.umontpellier.hai704i.comparateur.domaine.Modele.Incident;
import fr.umontpellier.hai704i.comparateur.domaine.Modele.Offre;
import fr.umontpellier.hai704i.comparateur.domaine.Modele.Reservation;
import fr.umontpellier.hai704i.comparateur.domaine.Modele.ReservationObtenue;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Une agence factice, sans réseau, dont on règle les offres, les incidents et les pannes. */
public class AgenceFactice implements Agence {

    private final String id;
    private final BigDecimal coefficient;
    private final List<Offre> offres = new ArrayList<>();
    private final List<Incident> incidentsHotels = new ArrayList<>();
    private final Map<String, Reservation> parCle = new LinkedHashMap<>();
    private Cause panne;
    public final List<String> clesRecues = new ArrayList<>();

    public AgenceFactice(String id, String marge) {
        this.id = id;
        this.coefficient = BigDecimal.ONE.add(new BigDecimal(marge));
    }

    public AgenceFactice avec(String offreId, String hotel, String chambre, String prixParNuitHotel, String prixTotalHotel) {
        offres.add(new Offre(id, offreId, offreId.split(":")[0], hotel, "Montpellier", 4, chambre, 2,
                prix(prixParNuitHotel), prix(prixTotalHotel)));
        return this;
    }

    public AgenceFactice avecIncidentHotel(String hotel, String cause) {
        incidentsHotels.add(new Incident(id, hotel, cause, "simulé"));
        return this;
    }

    public AgenceFactice enPanne(Cause cause) {
        this.panne = cause;
        return this;
    }

    /** La prochaine réservation sera FAITE, mais sa réponse « perdue » (délai dépassé côté appelant). */
    public void perdreLaProchaineReponse() {
        this.perdre = true;
    }

    private boolean perdre;

    private BigDecimal prix(String base) {
        return base == null ? null : new BigDecimal(base).multiply(coefficient).setScale(2, java.math.RoundingMode.HALF_UP);
    }

    private void verifier() {
        if (panne != null) {
            throw new Indisponibilite(id, panne, "panne simulée", List.of(), null);
        }
    }

    @Override
    public String id() {
        return id;
    }

    @Override
    public Recherche rechercher(Criteres criteres) {
        verifier();
        return new Recherche(offres, incidentsHotels);
    }

    @Override
    public Optional<Offre> consulter(String offreId) {
        verifier();
        return offres.stream().filter(o -> o.id().equals(offreId)).findFirst();
    }

    @Override
    public ReservationObtenue reserver(DemandeReservation d, String cle) {
        clesRecues.add(cle);
        verifier();
        Reservation deja = parCle.get(cle);
        if (deja != null) {
            return new ReservationObtenue(deja, true);
        }
        Offre offre = consulter(d.offreId()).orElseThrow(() -> new Refus(Motif.OFFRE_INCONNUE, "offre inconnue"));
        if (parCle.values().stream().anyMatch(r -> r.offreId().equals(d.offreId()) && r.statut().equals("CONFIRMEE"))) {
            throw new Refus(Motif.OFFRE_DEJA_PRISE, "Cette chambre est déjà réservée.");
        }
        String hotel = d.offreId().split(":")[0];
        var r = new Reservation(id, hotel + ":R-" + (parCle.size() + 1), "CONFIRMEE", d.offreId(), hotel,
                d.arrivee(), d.depart(), d.personnes(), d.nom(), d.prenom(), offre.prixTotal(), "\"1\"");
        parCle.put(cle, r);
        if (perdre) {
            perdre = false;
            throw new Indisponibilite(id, Cause.HOTEL_DELAI, "l'hôtel n'a pas répondu à temps", List.of(), null);
        }
        return new ReservationObtenue(r, false);
    }

    @Override
    public Reservation consulterReservation(String reference) {
        verifier();
        return parCle.values().stream().filter(r -> r.reference().equals(reference)).findFirst()
                .orElseThrow(() -> new Refus(Motif.RESERVATION_INCONNUE, "Réservation inconnue."));
    }

    @Override
    public Reservation modifierPersonnes(String reference, int personnes, String version) {
        Reservation r = consulterReservation(reference);
        if (!r.version().equals(version)) {
            throw new Refus(Motif.VERSION_PERIMEE, "version périmée");
        }
        var modifiee = new Reservation(id, r.reference(), r.statut(), r.offreId(), r.hotel(), r.arrivee(), r.depart(),
                personnes, r.nom(), r.prenom(), r.prixTotal(), "\"2\"");
        remplacer(r, modifiee);
        return modifiee;
    }

    @Override
    public void annuler(String reference) {
        Reservation r = consulterReservation(reference);
        remplacer(r, new Reservation(id, r.reference(), "ANNULEE", r.offreId(), r.hotel(), r.arrivee(), r.depart(),
                r.personnes(), r.nom(), r.prenom(), r.prixTotal(), "\"3\""));
    }

    private void remplacer(Reservation ancienne, Reservation nouvelle) {
        parCle.replaceAll((cle, r) -> r.reference().equals(ancienne.reference()) ? nouvelle : r);
    }
}
