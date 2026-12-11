package com.ms1.ms1.exception;

/** The external geocoding provider failed or timed out. Mapped to 502 Bad Gateway. */
public class GeocodingUnavailableException extends RuntimeException {

    public GeocodingUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
