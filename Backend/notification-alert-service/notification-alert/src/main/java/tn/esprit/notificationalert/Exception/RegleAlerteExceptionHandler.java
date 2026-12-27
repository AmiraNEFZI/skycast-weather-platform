package tn.esprit.notificationalert.Exception;

import jakarta.persistence.EntityNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import tn.esprit.notificationalert.Controller.AbonnementAlerteController;
import tn.esprit.notificationalert.Controller.RegleAlerteController;

@RestControllerAdvice(
        assignableTypes = {
                RegleAlerteController.class,
                AbonnementAlerteController.class
        })
public class RegleAlerteExceptionHandler {

    @ExceptionHandler(EntityNotFoundException.class)
    public ProblemDetail introuvable(EntityNotFoundException ex) {
        return ProblemDetail.forStatusAndDetail(
                HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail invalide(IllegalArgumentException ex) {
        return ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, ex.getMessage());
    }
}
