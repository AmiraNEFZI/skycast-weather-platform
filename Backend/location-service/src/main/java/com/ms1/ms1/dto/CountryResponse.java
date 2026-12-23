package com.ms1.ms1.dto;

import com.ms1.ms1.model.Country;

/** Public representation of a country. */
public record CountryResponse(Long id, String name, String isoCode) {

    public static CountryResponse from(Country country) {
        return new CountryResponse(country.getId(), country.getName(), country.getIsoCode());
    }
}
