package fr.umontpellier.hai704i.hotel.domaine;

public class OffreIntrouvable extends RuntimeException {

    public OffreIntrouvable(String id) {
        super("Aucune offre ne correspond à l'identifiant « " + id + " ».");
    }
}
