package com.skycast.favoritespreferences.dto;

import java.math.BigDecimal;

/**
 * DTO distant : reprend exactement les cles du JSON renvoye par MS1
 * pour GET /cities/{cityId}.
 */
public record CityDto(
        Long id,
        String name,
        BigDecimal latitude,
        BigDecimal longitude,
        Long countryId,
        Long timezoneId
) {
}
