package tn.esprit.weatherhistory.exception;

import feign.FeignException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.RestClientException;
import org.springframework.web.method.annotation.HandlerMethodValidationException;

import java.net.URI;
import java.time.Instant;
import java.util.stream.Collectors;

/**
 * Gestionnaire global des exceptions (format RFC 9457 Problem Details)
 * Messages en français, codes HTTP corrects
 */
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    /**
     * 404 : Ressource non trouvée
     */
    @ExceptionHandler(ResourceNotFoundException.class)
    public ProblemDetail handleResourceNotFound(ResourceNotFoundException ex) {
        log.warn("Ressource non trouvée : {}", ex.getMessage());

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.NOT_FOUND,
                ex.getMessage());
        problem.setTitle("Ressource non trouvée");
        problem.setProperty("timestamp", Instant.now());
        return problem;
    }

    /**
     * 409 : Conflit (doublon ville+date)
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail handleDataIntegrityViolation(DataIntegrityViolationException ex) {
        log.warn("Violation contrainte base de données : {}", ex.getMessage());

        String detail = "Une observation existe déjà pour cette ville et cette date";
        if (ex.getMessage() != null && ex.getMessage().contains("uq_ville_date")) {
            detail = "Une observation existe déjà pour cette ville et cette date";
        }

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT,
                detail);
        problem.setTitle("Conflit de données");
        problem.setProperty("timestamp", Instant.now());
        return problem;
    }

    /**
     * 503 : Données indispensables absentes d'un service externe
     */
    @ExceptionHandler(ServiceIndisponibleException.class)
    public ProblemDetail handleServiceIndisponible(ServiceIndisponibleException ex) {
        log.warn("Service indisponible : {}", ex.getMessage());

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.SERVICE_UNAVAILABLE,
                ex.getMessage());
        problem.setTitle("Service indisponible");
        problem.setProperty("timestamp", Instant.now());
        return problem;
    }

    /**
     * 409 : Conflit métier
     */
    @ExceptionHandler(ConflitException.class)
    public ProblemDetail handleConflict(ConflitException ex) {
        log.warn("Conflit : {}", ex.getMessage());

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT,
                ex.getMessage());
        problem.setTitle("Conflit de données");
        problem.setProperty("timestamp", Instant.now());
        return problem;
    }

    /**
     * 400 : Validation des champs (Bean Validation)
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidationErrors(MethodArgumentNotValidException ex) {
        log.warn("Erreur de validation : {}", ex.getMessage());

        String errors = ex.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .collect(Collectors.joining(", "));

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST,
                errors);
        problem.setTitle("Erreur de validation");
        problem.setProperty("timestamp", Instant.now());
        return problem;
    }

    /**
     * 400 : Validation métier
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail handleIllegalArgument(IllegalArgumentException ex) {
        log.warn("Argument invalide : {}", ex.getMessage());

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST,
                ex.getMessage());
        problem.setTitle("Requête invalide");
        problem.setProperty("timestamp", Instant.now());
        return problem;
    }

    /**
     * 404 : Ville inexistante dans MS1
     */
    @ExceptionHandler(FeignException.NotFound.class)
    public ProblemDetail handleFeignNotFound(FeignException.NotFound ex) {
        log.warn("Ville non trouvée dans MS1 : {}", ex.getMessage());

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.NOT_FOUND,
                "Ville inexistante dans le service de localisation (MS1)");
        problem.setTitle("Ville introuvable");
        problem.setProperty("timestamp", Instant.now());
        return problem;
    }

    /**
     * 502 : Service externe indisponible (MS1, MS3, Open-Meteo)
     */
    @ExceptionHandler({FeignException.class, RestClientException.class})
    public ProblemDetail handleServiceUnavailable(Exception ex) {
        log.error("Service externe indisponible : {}", ex.getMessage());

        String detail = "Un service externe est temporairement indisponible. Veuillez réessayer.";
        if (ex.getMessage() != null && ex.getMessage().contains("Open-Meteo")) {
            detail = "Le service météo Open-Meteo est indisponible. Veuillez réessayer plus tard.";
        }

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_GATEWAY,
                detail);
        problem.setTitle("Service indisponible");
        problem.setProperty("timestamp", Instant.now());
        return problem;
    }

    /**
     * 500 : Erreur interne
     */
    @ExceptionHandler(Exception.class)
    public ProblemDetail handleGenericError(Exception ex) {
        log.error("Erreur interne", ex);

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Une erreur interne est survenue");
        problem.setTitle("Erreur serveur");
        problem.setProperty("timestamp", Instant.now());
        return problem;
    }
}
