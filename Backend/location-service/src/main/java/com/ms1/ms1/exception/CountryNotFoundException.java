package com.ms1.ms1.exception;

/** Thrown when a requested country id does not exist. */
public class CountryNotFoundException extends RuntimeException {

    public CountryNotFoundException(Long countryId) {
        super("Country not found: " + countryId);
    }
}
