package fr.umontpellier.hai704i.hotel.service;

import fr.umontpellier.hai704i.hotel.depot.DepotReservations;
import fr.umontpellier.hai704i.hotel.domaine.CatalogueOffres;
import fr.umontpellier.hai704i.hotel.domaine.ClientReservation;
import fr.umontpellier.hai704i.hotel.domaine.DemandeReservation;
import fr.umontpellier.hai704i.hotel.domaine.Offre;
import fr.umontpellier.hai704i.hotel.domaine.PeriodeSejour;
import fr.umontpellier.hai704i.hotel.domaine.RechercheOffres;
import fr.umontpellier.hai704i.hotel.domaine.RefusReservation;
import fr.umontpellier.hai704i.hotel.domaine.Reservation;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static fr.umontpellier.hai704i.hotel.domaine.RefusReservation.Motif.*;

public final class ServiceReservations {

    private final CatalogueOffres catalogue;
    private final DepotReservations depot;

    public ServiceReservations(CatalogueOffres catalogue, DepotReservations depot) {
        this.catalogue = catalogue;
        this.depot = depot;
    }

    // Un verrou couvre la vérification et l'écriture dans le processus hôtel.
    public synchronized Creation creer(String agence, String cle, DemandeReservation demande) {
        var rejeu = depot.trouverRejeu(agence, cle);
        if (rejeu.isPresent()) {
            var premiere = rejeu.get();
            if (!premiere.demandeInitiale().equals(demande)) {
                throw new RefusReservation(CLE_REUTILISEE, "Cette clé a déjà servi pour une autre demande.");
            }
            return new Creation(depot.trouver(premiere.reference()).orElseThrow(), true);
        }

        Offre offre = offre(demande.offreId());
        validerCapacite(demande.personnes(), offre);
        if (!estDisponible(offre.id(), demande.periode())) {
            throw new RefusReservation(OFFRE_DEJA_PRISE, "Cette chambre est déjà réservée sur tout ou partie du séjour.");
        }

        BigDecimal prixTotal = offre.prixParNuit().multiply(BigDecimal.valueOf(demande.periode().nuits()));
        var reservation = new Reservation("R-" + UUID.randomUUID(), agence, offre.id(), demande.periode(),
                demande.personnes(), demande.client(), prixTotal, Reservation.Statut.CONFIRMEE, 1);
        depot.ajouter(reservation, cle, demande);
        return new Creation(reservation, false);
    }

    public synchronized Reservation consulter(String agence, String reference) {
        var reservation = depot.trouver(reference)
                .orElseThrow(() -> new RefusReservation(RESERVATION_INCONNUE, "Réservation inconnue."));
        if (!reservation.agence().equals(agence)) {
            throw new RefusReservation(ACCES_REFUSE, "Cette réservation appartient à une autre agence.");
        }
        return reservation;
    }

    public synchronized Reservation modifier(String agence, String reference, List<String> versions,
                                              ClientReservation client, Integer personnes) {
        var reservation = consulter(agence, reference);
        if (!versions.contains(Long.toString(reservation.version()))) {
            throw new RefusReservation(VERSION_PERIMEE, "Relisez la réservation pour obtenir son ETag courant.");
        }
        if (reservation.statut() == Reservation.Statut.ANNULEE) {
            throw new RefusReservation(RESERVATION_ANNULEE, "Une réservation annulée ne peut plus être modifiée.");
        }
        int nombre = personnes == null ? reservation.personnes() : personnes;
        validerCapacite(nombre, offre(reservation.offreId()));
        var modifiee = reservation.modifier(client == null ? reservation.client() : client, nombre);
        depot.mettreAJour(modifiee);
        return modifiee;
    }

    public synchronized void annuler(String agence, String reference) {
        var reservation = consulter(agence, reference);
        if (reservation.statut() != Reservation.Statut.ANNULEE) {
            depot.mettreAJour(reservation.annuler());
        }
    }

    public synchronized List<Offre> rechercherOffres(RechercheOffres recherche) {
        List<Offre> offres = catalogue.rechercher(recherche);
        if (recherche.arrivee() == null) {
            return offres;
        }
        PeriodeSejour periode = new PeriodeSejour(recherche.arrivee(), recherche.depart());
        return offres.stream().filter(offre -> estDisponible(offre.id(), periode)).toList();
    }

    private boolean estDisponible(String offreId, PeriodeSejour periode) {
        return depot.parOffre(offreId).stream()
                .noneMatch(r -> r.statut() == Reservation.Statut.CONFIRMEE && r.periode().chevauche(periode));
    }

    private Offre offre(String id) {
        return catalogue.trouver(id)
                .orElseThrow(() -> new RefusReservation(OFFRE_INCONNUE, "L'offre demandée n'existe pas."));
    }

    private static void validerCapacite(int personnes, Offre offre) {
        if (personnes < 1 || personnes > offre.capacite()) {
            throw RefusReservation.invalide("Le nombre de personnes doit être compris entre 1 et " + offre.capacite() + ".");
        }
    }

    public record Creation(Reservation reservation, boolean rejeu) {
    }
}
