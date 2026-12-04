package com.skycast.favoritespreferences.exception;

public class FavoriteLimitExceededException extends RuntimeException {
    public FavoriteLimitExceededException(String message) {
        super(message);
    }
}
