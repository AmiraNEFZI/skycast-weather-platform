package tn.esprit.weatherhistory.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;

/**
 * DTO de météo actuelle depuis MS3 (forecast-service).
 * Correspond à la réponse de GET /api/forecasts/actuelle/{villeId}.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record CurrentWeatherDto(
        String villeId,
        String cityName,
        Double temperature,
        Integer relativeHumidity,
        Double windSpeed,
        Integer weatherCode,
        String condition,
        Instant observationTime,
        Instant cachedAt
) {
}
