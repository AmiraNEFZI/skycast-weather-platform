package com.ms1.ms1.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Admin payload used to create or update a country. */
public record CountryRequest(
        @NotBlank @Size(max = 100) String name,
        @Size(max = 2)
        @Pattern(regexp = "^$|^[A-Za-z]{2}$", message = "isoCode must contain exactly 2 letters")
        String isoCode
) {
}
