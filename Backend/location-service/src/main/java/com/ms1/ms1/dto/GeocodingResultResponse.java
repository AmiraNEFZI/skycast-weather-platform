package com.ms1.ms1.dto;

import java.math.BigDecimal;

/** One geocoding candidate returned to the user. Not persisted by this endpoint. */
public record GeocodingResultResponse(
        Long openMeteoId,
        String name,
        String admin1,
        String country,
        String countryCode,
        String timezone,
        BigDecimal latitude,
        BigDecimal longitude
) {
}
