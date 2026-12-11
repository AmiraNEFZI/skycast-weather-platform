package com.ms1.ms1.dto;

import java.util.List;

/**
 * Raw response of https://geocoding-api.open-meteo.com/v1/search.
 * {@code results} is absent (null) when nothing matches.
 */
public record OpenMeteoSearchResponse(List<OpenMeteoPlace> results) {

    public record OpenMeteoPlace(
            Long id,
            String name,
            Double latitude,
            Double longitude,
            String country,
            String country_code,
            String admin1,
            String timezone,
            /** GeoNames feature code, e.g. PPLC (capital), PPL (populated place), PCLI (country), ADM1 (region). */
            String feature_code
    ) {
    }
}
