package com.ms1.ms1.dto;

import java.math.BigDecimal;

/**
 * Optional filter for {@code POST /admin/cities/detect-duplicates}.
 * All fields may be omitted; the endpoint then scans the whole catalogue.
 */
public record DuplicateDetectionRequest(
        String name,
        Long countryId,
        BigDecimal latitude,
        BigDecimal longitude,
        Long openMeteoId
) {
}
