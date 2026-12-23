package com.ms1.ms1.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Admin payload used to create or update a time zone. */
public record TimezoneRequest(
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Size(max = 100) String ianaName
) {
}
