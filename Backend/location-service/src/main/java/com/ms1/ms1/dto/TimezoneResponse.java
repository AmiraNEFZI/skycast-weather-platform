package com.ms1.ms1.dto;

import com.ms1.ms1.model.Timezone;

/** Public representation of a time zone. */
public record TimezoneResponse(Long id, String name, String ianaName) {

    public static TimezoneResponse from(Timezone timezone) {
        return new TimezoneResponse(timezone.getId(), timezone.getName(), timezone.getIanaName());
    }
}
