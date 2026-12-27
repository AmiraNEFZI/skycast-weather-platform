package tn.esprit.notificationalert.forecast;

public class ForecastAccessException extends RuntimeException {

    public ForecastAccessException(String message) {
        super(message);
    }

    public ForecastAccessException(
            String message,
            Throwable cause) {

        super(message, cause);
    }
}