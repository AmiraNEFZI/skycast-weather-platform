package com.skycast.forecastservice.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/** HTTP 429 – l'utilisateur a atteint sa limite de 10 activités à venir */
@ResponseStatus(HttpStatus.TOO_MANY_REQUESTS)
public class ActivityLimitException extends RuntimeException {
    public ActivityLimitException(String message) {
        super(message);
    }
}
