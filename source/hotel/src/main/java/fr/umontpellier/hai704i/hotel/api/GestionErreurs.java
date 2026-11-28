package fr.umontpellier.hai704i.hotel.api;

import fr.umontpellier.hai704i.hotel.domaine.OffreIntrouvable;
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

@RestControllerAdvice
public class GestionErreurs extends ResponseEntityExceptionHandler {

    private static final String TYPES = "https://hai704i.example/probleme/";
    private static final Logger JOURNAL = LoggerFactory.getLogger(GestionErreurs.class);

    @ExceptionHandler(OffreIntrouvable.class)
    ResponseEntity<Object> offreIntrouvable(OffreIntrouvable erreur, WebRequest requete) {
        ProblemDetail probleme = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, erreur.getMessage());
        probleme.setType(URI.create(TYPES + "offre-inconnue"));
        probleme.setTitle("Offre inconnue");
        return createResponseEntity(probleme, HttpHeaders.EMPTY, HttpStatus.NOT_FOUND, requete);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<Object> erreurInterne(Exception erreur, WebRequest requete) {
        JOURNAL.error("Erreur inattendue du service hôtel", erreur);
        return createResponseEntity(null, HttpHeaders.EMPTY, HttpStatus.INTERNAL_SERVER_ERROR, requete);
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

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException erreur, HttpHeaders entetes, HttpStatusCode statut,
            WebRequest requete) {
        var probleme = ProblemDetail.forStatusAndDetail(statut, "Le corps JSON est absent ou illisible.");
        return handleExceptionInternal(erreur, probleme, entetes, statut, requete);
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException erreur, HttpHeaders entetes, HttpStatusCode statut,
            WebRequest requete) {
        String champs = erreur.getBindingResult().getFieldErrors().stream()
                .map(champ -> champ.getField() + " (" + champ.getDefaultMessage() + ")")
                .distinct()
                .collect(Collectors.joining(", "));
        String detail = champs.isEmpty() ? "La demande ne respecte pas les contraintes."
                : "Champs invalides : " + champs + ".";
        var probleme = ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_CONTENT, detail);
        return handleExceptionInternal(erreur, probleme, entetes, HttpStatus.UNPROCESSABLE_CONTENT, requete);
    }

    @Override
    protected ResponseEntity<Object> createResponseEntity(
            Object corps, HttpHeaders entetes, HttpStatusCode statut, WebRequest requete) {
        ProblemDetail probleme = corps instanceof ProblemDetail dejaPrepare
                ? dejaPrepare : ProblemDetail.forStatus(statut);

        if (probleme.getType() == null || URI.create("about:blank").equals(probleme.getType())) {
            probleme.setType(URI.create(TYPES + typeParDefaut(statut.value())));
            probleme.setTitle(titreParDefaut(statut.value(), probleme.getTitle()));
        }
        if (statut.is5xxServerError()) {
            probleme.setDetail("Le service hôtel n'a pas pu traiter la demande.");
        } else if (probleme.getDetail() == null || probleme.getDetail().isBlank()) {
            probleme.setDetail(probleme.getTitle() + ".");
        }
        if (probleme.getInstance() == null && requete instanceof ServletWebRequest servlet) {
            probleme.setInstance(URI.create(servlet.getRequest().getRequestURI()));
        }

        // Spring fournit notamment Allow sur le 405 et Accept sur le 415.
        HttpHeaders reponse = new HttpHeaders();
        reponse.putAll(entetes);
        reponse.setContentType(MediaType.APPLICATION_PROBLEM_JSON);
        return super.createResponseEntity(probleme, reponse, statut, requete);
    }

    private static String typeParDefaut(int statut) {
        return switch (statut) {
            case 400 -> "requete-illisible";
            case 404 -> "ressource-inconnue";
            case 405 -> "methode-non-permise";
            case 406 -> "format-non-acceptable";
            case 415 -> "format-non-supporte";
            case 422 -> "demande-invalide";
            default -> "statut-" + statut;
        };
    }

    private static String titreParDefaut(int statut, String titre) {
        return switch (statut) {
            case 400 -> "Requête illisible";
            case 404 -> "Ressource inconnue";
            case 405 -> "Méthode non permise";
            case 406 -> "Format de réponse non acceptable";
            case 415 -> "Format de requête non pris en charge";
            case 422 -> "Demande invalide";
            case 500 -> "Erreur interne";
            default -> titre;
        };
    }
}
