package com.ms1.ms1.exception;

import org.springframework.http.HttpStatus;

/**
 * A synchronous call to another SkyCast microservice failed or returned an error.
 *
 * <p>The carried {@link HttpStatus} is the status MS1 returns to its own caller, following the
 * team contract §5 error translation: 404 (not found), 409 (conflict), 502 (unreadable response)
 * and 503 (service unavailable).</p>
 */
public class RemoteServiceException extends RuntimeException {

    private final HttpStatus status;

    public RemoteServiceException(HttpStatus status, String message, Throwable cause) {
        super(message, cause);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
