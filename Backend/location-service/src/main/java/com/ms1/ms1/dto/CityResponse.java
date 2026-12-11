package com.ms1.ms1.dto;

import com.ms1.ms1.model.City;

import java.math.BigDecimal;

/** Public contract for a city (see the MS1 documentation, section 6). */
public record CityResponse(
        Long id,
        String name,
        BigDecimal latitude,
        BigDecimal longitude,
        Long countryId,
        Long timezoneId
) {
    public static CityResponse from(City city) {
        return new CityResponse(
                city.getId(),
                city.getName(),
                city.getLatitude(),
                city.getLongitude(),
                city.getCountry().getId(),
                city.getTimezone().getId()
        );
    }
}
