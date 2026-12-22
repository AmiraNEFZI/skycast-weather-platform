package com.ms1.ms1.dto;

import com.ms1.ms1.model.City;

import java.math.BigDecimal;

/**
 * Public contract for a city (see the MS1 documentation, section 6).
 *
 * <p>{@code id} is the BIGINT project city identifier (team contract §4) stored by MS4 as
 * {@code locationId}. {@code villeId} is MS1's legacy stable slug kept for backward compatibility
 * with existing REST clients (for example {@code "sfax"}).</p>
 */
public record CityResponse(
        Long id,
        String villeId,
        String name,
        BigDecimal latitude,
        BigDecimal longitude,
        Long countryId,
        String countryCode,
        String country,
        Long timezoneId,
        String timezone,
        Long openMeteoId
) {
    public static CityResponse from(City city) {
        var country = city.getCountry();
        var timezone = city.getTimezone();
        return new CityResponse(
                city.getId(),
                city.getVilleId(),
                city.getName(),
                city.getLatitude(),
                city.getLongitude(),
                country.getId(),
                country.getIsoCode(),
                country.getName(),
                timezone.getId(),
                timezone.getIanaName(),
                city.getOpenMeteoId()
        );
    }
}
