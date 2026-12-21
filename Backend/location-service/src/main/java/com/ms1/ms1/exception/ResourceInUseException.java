package com.ms1.ms1.exception;

/** Thrown when a country or time zone is still referenced by at least one city. */
public class ResourceInUseException extends RuntimeException {

    public ResourceInUseException(String message) {
        super(message);
    }
}
