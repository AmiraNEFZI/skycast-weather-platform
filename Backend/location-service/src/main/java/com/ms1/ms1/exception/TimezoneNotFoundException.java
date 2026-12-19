package com.ms1.ms1.exception;

/** Thrown when a requested time zone id does not exist. */
public class TimezoneNotFoundException extends RuntimeException {

    public TimezoneNotFoundException(Long timezoneId) {
        super("Time zone not found: " + timezoneId);
    }
}
