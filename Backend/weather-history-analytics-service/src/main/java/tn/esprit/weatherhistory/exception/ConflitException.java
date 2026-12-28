package tn.esprit.weatherhistory.exception;

/**
 * Exception levée quand une opération entre en conflit avec une ressource existante (409).
 */
public class ConflitException extends RuntimeException {
    public ConflitException(String message) {
        super(message);
    }
}
