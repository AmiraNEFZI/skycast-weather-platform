package com.ms1.ms1.exception;

/** Thrown when a city, country or time zone would violate a uniqueness rule. */
public class DuplicateResourceException extends RuntimeException {

    public DuplicateResourceException(String message) {
        super(message);
    }
}
