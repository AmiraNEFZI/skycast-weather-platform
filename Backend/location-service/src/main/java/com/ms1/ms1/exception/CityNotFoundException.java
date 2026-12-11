package com.ms1.ms1.exception;

public class CityNotFoundException extends RuntimeException {

    public CityNotFoundException(Long cityId) {
        super("City not found: " + cityId);
    }
}
