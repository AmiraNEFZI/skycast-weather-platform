package com.skycast.favoritespreferences.exception;

import feign.FeignException;
import feign.codec.DecodeException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {
    
    @ExceptionHandler(FavoriteNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleFavoriteNotFound(
            FavoriteNotFoundException ex, WebRequest request) {
        Map<String, Object> body = new HashMap<>();
        body.put("timestamp", LocalDateTime.now());
        body.put("status", HttpStatus.NOT_FOUND.value());
        body.put("error", "Not Found");
        body.put("message", ex.getMessage());
        body.put("path", request.getDescription(false).replace("uri=", ""));
        return new ResponseEntity<>(body, HttpStatus.NOT_FOUND);
    }
    
    @ExceptionHandler(FavoriteAlreadyExistsException.class)
    public ResponseEntity<Map<String, Object>> handleFavoriteAlreadyExists(
            FavoriteAlreadyExistsException ex, WebRequest request) {
        Map<String, Object> body = new HashMap<>();
        body.put("timestamp", LocalDateTime.now());
        body.put("status", HttpStatus.CONFLICT.value());
        body.put("error", "Conflict");
        body.put("message", ex.getMessage());
        body.put("path", request.getDescription(false).replace("uri=", ""));
        return new ResponseEntity<>(body, HttpStatus.CONFLICT);
    }
    
    @ExceptionHandler(FavoriteLimitExceededException.class)
    public ResponseEntity<Map<String, Object>> handleFavoriteLimitExceeded(
            FavoriteLimitExceededException ex, WebRequest request) {
        Map<String, Object> body = new HashMap<>();
        body.put("timestamp", LocalDateTime.now());
        body.put("status", HttpStatus.CONFLICT.value());
        body.put("error", "Conflict");
        body.put("message", ex.getMessage());
        body.put("path", request.getDescription(false).replace("uri=", ""));
        return new ResponseEntity<>(body, HttpStatus.CONFLICT);
    }
    
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidationExceptions(
            MethodArgumentNotValidException ex, WebRequest request) {
        Map<String, Object> body = new HashMap<>();
        body.put("timestamp", LocalDateTime.now());
        body.put("status", HttpStatus.BAD_REQUEST.value());
        body.put("error", "Validation Error");
        
        Map<String, String> errors = new HashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(error ->
            errors.put(error.getField(), error.getDefaultMessage())
        );
        body.put("errors", errors);
        body.put("path", request.getDescription(false).replace("uri=", ""));
        return new ResponseEntity<>(body, HttpStatus.BAD_REQUEST);
    }
    
    // ===== Erreurs de la communication synchrone avec MS1 (OpenFeign) =====
    
    /** MS1 a repondu 404 : la ville n'existe pas */
    @ExceptionHandler(FeignException.NotFound.class)
    public ResponseEntity<Map<String, Object>> handleCityNotFound(
            FeignException.NotFound ex, WebRequest request) {
        return remoteError(HttpStatus.NOT_FOUND, "City not found in MS1 (location-service)", ex, request);
    }
    
    /** La reponse de MS1 n'est pas lisible par CityDto */
    @ExceptionHandler(DecodeException.class)
    public ResponseEntity<Map<String, Object>> handleUnreadableResponse(
            DecodeException ex, WebRequest request) {
        return remoteError(HttpStatus.BAD_GATEWAY, "Unreadable response from MS1 (location-service)", ex, request);
    }
    
    /** MS1 arrete, absent d'Eureka, trop lent ou en erreur (inclut RetryableException) */
    @ExceptionHandler(FeignException.class)
    public ResponseEntity<Map<String, Object>> handleRemoteServiceUnavailable(
            FeignException ex, WebRequest request) {
        return remoteError(HttpStatus.SERVICE_UNAVAILABLE, "MS1 (location-service) is unavailable", ex, request);
    }
    
    private ResponseEntity<Map<String, Object>> remoteError(
            HttpStatus status, String message, FeignException ex, WebRequest request) {
        log.warn("[MS4 -> MS1] {} : {}", message, ex.getMessage());
        Map<String, Object> body = new HashMap<>();
        body.put("timestamp", LocalDateTime.now());
        body.put("status", status.value());
        body.put("error", status.getReasonPhrase());
        body.put("message", message);
        body.put("path", request.getDescription(false).replace("uri=", ""));
        return new ResponseEntity<>(body, status);
    }
    
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleGlobalException(
            Exception ex, WebRequest request) {
        Map<String, Object> body = new HashMap<>();
        body.put("timestamp", LocalDateTime.now());
        body.put("status", HttpStatus.INTERNAL_SERVER_ERROR.value());
        body.put("error", "Internal Server Error");
        body.put("message", ex.getMessage());
        body.put("path", request.getDescription(false).replace("uri=", ""));
        return new ResponseEntity<>(body, HttpStatus.INTERNAL_SERVER_ERROR);
    }
}
