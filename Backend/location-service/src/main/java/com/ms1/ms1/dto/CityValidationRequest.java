package com.ms1.ms1.dto;

import java.math.BigDecimal;

/**
 * A candidate geographic record submitted to {@code POST /admin/cities/validate}.
 * Validation is performed by the service so every item gets its own error list.
 */
public record CityValidationRequest(
        String name,
        BigDecimal latitude,
        BigDecimal longitude,
        Long countryId,
        Long timezoneId,
        Long openMeteoId,
        String villeId
) {
}
