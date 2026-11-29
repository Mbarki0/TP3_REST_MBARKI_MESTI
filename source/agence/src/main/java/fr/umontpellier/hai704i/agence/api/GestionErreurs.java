package fr.umontpellier.hai704i.agence.api;

import fr.umontpellier.hai704i.agence.api.vue.Vues.IncidentVue;
import fr.umontpellier.hai704i.agence.domaine.CriteresRecherche.CriteresInvalides;
import fr.umontpellier.hai704i.agence.domaine.FournisseurIndisponible;
import fr.umontpellier.hai704i.agence.domaine.RechercheImpossible;
import fr.umontpellier.hai704i.agence.domaine.RefusMetier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.net.URI;
import java.util.stream.Collectors;

/**
 * Toutes les erreurs de l'agence sortent en {@code application/problem+json} (RFC 9457).
 *
 * <p>La règle qui sépare les familles :
 * <ul>
 *   <li><b>refus métier</b> (4xx) — la demande a été comprise et refusée, par l'agence
 *       ou par l'hôtel ; le statut de l'hôtel est conservé (409, 412, 422…) ;</li>
 *   <li><b>défaillance en amont</b> (502/504) — l'agence n'a rien pu obtenir de l'hôtel.
 *       Ce n'est pas la faute du client, et ce n'est pas un 500 de l'agence : le code
 *       dit que le problème est derrière elle.</li>
 * </ul>
 */
@RestControllerAdvice
public class GestionErreurs extends ResponseEntityExceptionHandler {

    private static final String TYPES = "https://hai704i.example/probleme/";
    private static final Logger JOURNAL = LoggerFactory.getLogger(GestionErreurs.class);

    @ExceptionHandler(CriteresInvalides.class)
    ResponseEntity<Object> criteresInvalides(CriteresInvalides e, WebRequest requete) {
        return probleme(HttpStatus.UNPROCESSABLE_CONTENT, "criteres-invalides", "Critères invalides",
                e.getMessage(), requete);
    }

    @ExceptionHandler(OffresControleur.OffreIntrouvable.class)
    ResponseEntity<Object> offreIntrouvable(OffresControleur.OffreIntrouvable e, WebRequest requete) {
        return probleme(HttpStatus.NOT_FOUND, "offre-inconnue", "Offre inconnue", e.getMessage(), requete);
    }

    @ExceptionHandler(RefusMetier.class)
    ResponseEntity<Object> refus(RefusMetier e, WebRequest requete) {
        return switch (e.motif()) {
            // Offre inconnue DANS UN CORPS de création : la requête est bien formée mais
            // désigne une offre qui n'existe pas → 422 (même choix que l'hôtel).
            case OFFRE_INCONNUE -> probleme(HttpStatus.UNPROCESSABLE_CONTENT, "offre-inconnue",
                    "Offre inconnue", e.getMessage(), requete);
            case OFFRE_DEJA_PRISE -> probleme(HttpStatus.CONFLICT, "offre-deja-prise",
                    "Offre déjà prise", e.getMessage(), requete);
            case DEMANDE_INVALIDE -> probleme(HttpStatus.UNPROCESSABLE_CONTENT, "demande-invalide",
                    "Demande invalide", e.getMessage(), requete);
            case CLE_REUTILISEE -> probleme(HttpStatus.UNPROCESSABLE_CONTENT, "cle-idempotence-reutilisee",
                    "Clé d'idempotence réutilisée", e.getMessage(), requete);
            case RESERVATION_INCONNUE -> probleme(HttpStatus.NOT_FOUND, "reservation-inconnue",
                    "Réservation inconnue", e.getMessage(), requete);
            case VERSION_PERIMEE -> probleme(HttpStatus.PRECONDITION_FAILED, "version-perimee",
                    "Version périmée", e.getMessage(), requete);
            case RESERVATION_ANNULEE -> probleme(HttpStatus.CONFLICT, "reservation-annulee",
                    "Réservation annulée", e.getMessage(), requete);
            // L'hôtel a refusé le secret DE L'AGENCE : le client de l'agence n'y peut rien,
            // et s'authentifier ne changerait rien. C'est un problème entre l'agence et son
            // amont, d'où 502 et non 401.
            case AGENCE_NON_AUTORISEE -> probleme(HttpStatus.BAD_GATEWAY, "agence-non-autorisee",
                    "Agence refusée par l'hôtel", e.getMessage(), requete);
        };
    }

    /** Une opération sur UN hôtel (offre, réservation) qui n'a pas abouti à cause de cet hôtel. */
    @ExceptionHandler(FournisseurIndisponible.class)
    ResponseEntity<Object> fournisseurIndisponible(FournisseurIndisponible e, WebRequest requete) {
        var incident = e.incident();
        boolean delai = incident.cause().estUnDelai();
        ProblemDetail corps = corps(delai ? HttpStatus.GATEWAY_TIMEOUT : HttpStatus.BAD_GATEWAY,
                delai ? "hotel-delai-depasse" : "hotel-indisponible",
                delai ? "Hôtel trop lent" : "Hôtel indisponible",
                "Hôtel « " + incident.fournisseur() + " » : " + incident.detail());
        corps.setProperty("incidents", java.util.List.of(IncidentVue.depuis(incident)));
        return createResponseEntity(corps, HttpHeaders.EMPTY, HttpStatusCode.valueOf(corps.getStatus()), requete);
    }

    /** Recherche : AUCUN hôtel n'a répondu. 504 si tous les échecs sont des délais, sinon 502. */
    @ExceptionHandler(RechercheImpossible.class)
    ResponseEntity<Object> rechercheImpossible(RechercheImpossible e, WebRequest requete) {
        boolean delais = e.uniquementDesDelais();
        ProblemDetail corps = corps(delais ? HttpStatus.GATEWAY_TIMEOUT : HttpStatus.BAD_GATEWAY,
                delais ? "hotels-delai-depasse" : "hotels-indisponibles",
                delais ? "Aucun hôtel n'a répondu à temps" : "Aucun hôtel disponible",
                e.getMessage());
        corps.setProperty("incidents", e.incidents().stream().map(IncidentVue::depuis).toList());
        return createResponseEntity(corps, HttpHeaders.EMPTY, HttpStatusCode.valueOf(corps.getStatus()), requete);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<Object> erreurInterne(Exception e, WebRequest requete) {
        JOURNAL.error("Erreur inattendue de l'agence", e);
        return createResponseEntity(null, HttpHeaders.EMPTY, HttpStatus.INTERNAL_SERVER_ERROR, requete);
    }

    // ------------------------------------------------------------------ erreurs du noyau Spring MVC

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException erreur, HttpHeaders entetes, HttpStatusCode statut, WebRequest requete) {
        String champs = erreur.getBindingResult().getFieldErrors().stream()
                .map(champ -> champ.getField() + " (" + champ.getDefaultMessage() + ")")
                .distinct()
                .collect(Collectors.joining(", "));
        var probleme = ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_CONTENT,
                champs.isEmpty() ? "La demande ne respecte pas les contraintes." : "Champs invalides : " + champs + ".");
        return handleExceptionInternal(erreur, probleme, entetes, HttpStatus.UNPROCESSABLE_CONTENT, requete);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException erreur, HttpHeaders entetes, HttpStatusCode statut, WebRequest requete) {
        var probleme = ProblemDetail.forStatusAndDetail(statut,
                "Le corps JSON est absent ou illisible (dates attendues au format AAAA-MM-JJ).");
        return handleExceptionInternal(erreur, probleme, entetes, statut, requete);
    }

    @Override
    protected ResponseEntity<Object> handleTypeMismatch(
            TypeMismatchException erreur, HttpHeaders entetes, HttpStatusCode statut, WebRequest requete) {
        if (erreur instanceof MethodArgumentTypeMismatchException parametre) {
            var probleme = ProblemDetail.forStatusAndDetail(statut,
                    "Le paramètre « " + parametre.getName() + " » a un format illisible.");
            return handleExceptionInternal(erreur, probleme, entetes, statut, requete);
        }
        return super.handleTypeMismatch(erreur, entetes, statut, requete);
    }

    /** Point de passage commun : type, titre, détail et instance toujours renseignés. */
    @Override
    protected ResponseEntity<Object> createResponseEntity(
            Object corps, HttpHeaders entetes, HttpStatusCode statut, WebRequest requete) {
        ProblemDetail probleme = corps instanceof ProblemDetail p ? p : ProblemDetail.forStatus(statut);
        if (probleme.getType() == null || URI.create("about:blank").equals(probleme.getType())) {
            probleme.setType(URI.create(TYPES + typeParDefaut(statut.value())));
            if (probleme.getTitle() == null || statut.value() == 400 || statut.value() == 422) {
                probleme.setTitle(titreParDefaut(statut.value(), probleme.getTitle()));
            }
        }
        if (statut.value() == 500) {
            probleme.setDetail("L'agence n'a pas pu traiter la demande.");
        } else if (probleme.getDetail() == null || probleme.getDetail().isBlank()) {
            probleme.setDetail(probleme.getTitle() + ".");
        }
        if (probleme.getInstance() == null && requete instanceof ServletWebRequest servlet) {
            probleme.setInstance(URI.create(servlet.getRequest().getRequestURI()));
        }
        HttpHeaders reponse = new HttpHeaders();
        reponse.putAll(entetes); // Allow sur le 405, Accept sur le 415 : fournis par Spring
        reponse.setContentType(MediaType.APPLICATION_PROBLEM_JSON);
        return super.createResponseEntity(probleme, reponse, statut, requete);
    }

    private ResponseEntity<Object> probleme(HttpStatus statut, String type, String titre, String detail,
                                            WebRequest requete) {
        return createResponseEntity(corps(statut, type, titre, detail), HttpHeaders.EMPTY, statut, requete);
    }

    private static ProblemDetail corps(HttpStatus statut, String type, String titre, String detail) {
        ProblemDetail corps = ProblemDetail.forStatusAndDetail(statut, detail);
        corps.setType(URI.create(TYPES + type));
        corps.setTitle(titre);
        return corps;
    }

    private static String typeParDefaut(int statut) {
        return switch (statut) {
            case 400 -> "requete-illisible";
            case 404 -> "ressource-inconnue";
            case 405 -> "methode-non-permise";
            case 406 -> "format-non-acceptable";
            case 415 -> "format-non-supporte";
            case 422 -> "demande-invalide";
            case 428 -> "if-match-requis";
            default -> "statut-" + statut;
        };
    }

    private static String titreParDefaut(int statut, String titre) {
        return switch (statut) {
            case 400 -> "Requête illisible";
            case 404 -> "Ressource inconnue";
            case 422 -> "Demande invalide";
            case 428 -> "If-Match requis";
            case 500 -> "Erreur interne";
            default -> titre;
        };
    }
}
