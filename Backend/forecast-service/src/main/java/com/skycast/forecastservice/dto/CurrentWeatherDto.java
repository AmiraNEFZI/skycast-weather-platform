package com.skycast.forecastservice.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * DTO pour la météo actuelle d'une ville.
 * Retourné par GET /api/forecasts/actuelle/{villeId}.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CurrentWeatherDto {
    private String villeId;
    private String cityName;
    private Double temperature;           // °C
    private Integer relativeHumidity;     // %
    private Double windSpeed;             // km/h
    private Integer weatherCode;          // Open-Meteo weather code
    private String condition;             // Mapped condition (ENSOLEILLE, NUAGEUX, PLUIE, etc.)
    private Instant observationTime;      // Time of the observation
    private Instant cachedAt;             // When this response was cached
}
