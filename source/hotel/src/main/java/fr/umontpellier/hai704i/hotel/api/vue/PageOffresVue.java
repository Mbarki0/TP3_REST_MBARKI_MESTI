package fr.umontpellier.hai704i.hotel.api.vue;

import java.util.List;
import java.util.Map;

public record PageOffresVue(List<OffreVue> elements, int page, int taille, int total,
                            Map<String, String> liens) {
}
