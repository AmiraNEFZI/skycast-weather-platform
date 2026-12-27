package com.skycast.forecastservice.service;

import com.skycast.forecastservice.client.dto.VilleDto;
import com.skycast.forecastservice.dto.CurrentWeatherDto;
import com.skycast.forecastservice.enums.ConditionMeteo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.time.Instant;
import java.util.Map;

/**
 * Service pour récupérer la météo actuelle depuis Open-Meteo.
 * Les résultats sont cachés 10 minutes (défini dans CacheConfig).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CurrentWeatherService {

    private final VilleService villeService;

    private static final String OPEN_METEO_CURRENT_URL =
        "https://api.open-meteo.com/v1/forecast"
        + "?latitude={lat}&longitude={lon}"
        + "&current=temperature_2m,relative_humidity_2m,wind_speed_10m,weather_code"
        + "&timezone={tz}";

    /**
     * Récupère la météo actuelle pour une ville.
     * Résultat caché 10 minutes (clé = villeId).
     */
    @Cacheable(value = "currentWeather", key = "#villeId")
    public CurrentWeatherDto getCurrentWeather(String villeId) {
        log.info("[MS3-CurrentWeather] Fetching current weather for villeId={}", villeId);

        // 1. Get city coordinates from MS1
        VilleDto ville = villeService.getVille(villeId);

        // 2. Call Open-Meteo
        RestTemplate rest = new RestTemplate();
        Map<String, Object> body;
        try {
            body = rest.getForObject(OPEN_METEO_CURRENT_URL, Map.class,
                    ville.getLatitude(),
                    ville.getLongitude(),
                    ville.getTimezone() != null ? ville.getTimezone() : "auto");
        } catch (Exception e) {
            log.error("[MS3-CurrentWeather] Open-Meteo call failed for villeId={}: {}", villeId, e.getMessage());
            throw new RuntimeException("Open-Meteo indisponible pour villeId=" + villeId, e);
        }

        if (body == null) {
            log.error("[MS3-CurrentWeather] Empty response from Open-Meteo for villeId={}", villeId);
            throw new RuntimeException("Réponse vide d'Open-Meteo pour villeId=" + villeId);
        }

        // 3. Parse current weather data
        @SuppressWarnings("unchecked")
        Map<String, Object> current = (Map<String, Object>) body.get("current");
        if (current == null) {
            throw new RuntimeException("No 'current' data in Open-Meteo response for villeId=" + villeId);
        }

        Double temperature = parseDouble(current.get("temperature_2m"));
        Integer humidity = parseInteger(current.get("relative_humidity_2m"));
        Double windSpeed = parseDouble(current.get("wind_speed_10m"));
        Integer weatherCode = parseInteger(current.get("weather_code"));
        String timeStr = (String) current.get("time");
        // Open-Meteo returns time without seconds: "2026-12-26T17:30"
        // Add ":00" for seconds before parsing as Instant
        Instant observationTime = timeStr != null ? Instant.parse(timeStr + ":00Z") : Instant.now();

        // 4. Map weather code to condition
        String condition = mapWeatherCodeToCondition(weatherCode);

        // 5. Build and return DTO
        return CurrentWeatherDto.builder()
                .villeId(villeId)
                .cityName(ville.getName())
                .temperature(temperature)
                .relativeHumidity(humidity)
                .windSpeed(windSpeed)
                .weatherCode(weatherCode)
                .condition(condition)
                .observationTime(observationTime)
                .cachedAt(Instant.now())
                .build();
    }

    /**
     * Map Open-Meteo weather code to SkyCast condition.
     * Based on WMO Weather interpretation codes:
     * https://open-meteo.com/en/docs
     */
    private String mapWeatherCodeToCondition(Integer code) {
        if (code == null) return ConditionMeteo.ENSOLEILLE.name();

        return switch (code) {
            case 0 -> ConditionMeteo.ENSOLEILLE.name();              // Clear sky
            case 1, 2 -> ConditionMeteo.PARTIELLEMENT_NUAGEUX.name(); // Mainly clear, partly cloudy
            case 3 -> ConditionMeteo.NUAGEUX.name();                 // Overcast
            case 45, 48 -> ConditionMeteo.BROUILLARD.name();         // Fog
            case 51, 53, 55 -> ConditionMeteo.BRUINE.name();         // Drizzle
            case 56, 57 -> ConditionMeteo.BRUINE.name();             // Freezing drizzle
            case 61, 63, 65 -> ConditionMeteo.PLUIE.name();          // Rain
            case 66, 67 -> ConditionMeteo.PLUIE.name();              // Freezing rain
            case 71, 73, 75 -> ConditionMeteo.NEIGE.name();          // Snow fall
            case 77 -> ConditionMeteo.NEIGE.name();                  // Snow grains
            case 80, 81, 82 -> ConditionMeteo.PLUIE.name();          // Rain showers
            case 85, 86 -> ConditionMeteo.NEIGE.name();              // Snow showers
            case 95 -> ConditionMeteo.ORAGE.name();                  // Thunderstorm
            case 96, 99 -> ConditionMeteo.ORAGE.name();              // Thunderstorm with hail
            default -> ConditionMeteo.ENSOLEILLE.name();
        };
    }

    private Double parseDouble(Object value) {
        if (value == null) return null;
        if (value instanceof Number) return ((Number) value).doubleValue();
        try {
            return Double.parseDouble(value.toString());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private Integer parseInteger(Object value) {
        if (value == null) return null;
        if (value instanceof Number) return ((Number) value).intValue();
        try {
            return Integer.parseInt(value.toString());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
