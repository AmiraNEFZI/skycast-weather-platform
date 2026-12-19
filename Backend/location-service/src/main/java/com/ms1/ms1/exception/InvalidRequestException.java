package com.ms1.ms1.exception;

/** Thrown when a request is syntactically valid JSON but semantically invalid. */
public class InvalidRequestException extends RuntimeException {

    public InvalidRequestException(String message) {
        super(message);
    }
}
