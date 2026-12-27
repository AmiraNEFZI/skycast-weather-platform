package com.skycast.forecastservice.exception;

/**
 * Exception levée lorsque MS1 retourne une réponse invalide (502 Bad Gateway)
 */
public class BadGatewayException extends RuntimeException {
    public BadGatewayException(String message) {
        super(message);
    }
    
    public BadGatewayException(String message, Throwable cause) {
        super(message, cause);
    }
}
