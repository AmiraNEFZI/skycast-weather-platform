package tn.esprit.irrigation.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;

/**
 * DTO représentant une ville de MS1 (service location).
 * JSON EXACT de GET /cities/{cityId} : CityResponse record chez MS1.
 * Propriétés inconnues tolérées (@JsonIgnoreProperties).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record VilleDto(
        Long id,
        String name,
        BigDecimal latitude,
        BigDecimal longitude,
        Long countryId,
        Long timezoneId
) {}
