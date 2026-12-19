package com.ms1.ms1.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Admin payload used to create or update a city.
 *
 * <p>{@code villeId} is optional on creation: when omitted, a unique slug is generated from the
 * name (for example {@code "La Marsa"} becomes {@code "la-marsa"}). It is kept stable on updates.</p>
 */
public record CityRequest(
        @NotBlank @Size(max = 150) String name,
        @NotNull @DecimalMin("-90") @DecimalMax("90") BigDecimal latitude,
        @NotNull @DecimalMin("-180") @DecimalMax("180") BigDecimal longitude,
        @NotNull Long countryId,
        @NotNull Long timezoneId,
        Long openMeteoId,
        @Size(max = 120)
        @Pattern(regexp = "^$|^[a-z0-9]+(?:-[a-z0-9]+)*$",
                message = "villeId must be a lowercase slug such as 'sfax' or 'la-marsa'")
        String villeId
) {
}
