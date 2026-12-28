package tn.esprit.weatherhistory.exception;

/**
 * Exception levée quand un service externe répond mais sans les données nécessaires (503).
 */
public class ServiceIndisponibleException extends RuntimeException {
    public ServiceIndisponibleException(String message) {
        super(message);
    }
}
