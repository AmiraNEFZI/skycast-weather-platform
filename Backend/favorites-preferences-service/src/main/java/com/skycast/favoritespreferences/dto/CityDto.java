package com.skycast.favoritespreferences.dto;

import java.math.BigDecimal;

/**
 * DTO distant : reprend les cles utiles du JSON renvoye par MS1
 * pour GET /cities/{cityId} (memes noms que chez MS1).
 */
public record CityDto(
        Long id,
        String name,
        BigDecimal latitude,
        BigDecimal longitude,
        Long countryId,
        String countryCode, // code ISO, ex. "TN" (peut etre null)
        Long timezoneId
) {
}
