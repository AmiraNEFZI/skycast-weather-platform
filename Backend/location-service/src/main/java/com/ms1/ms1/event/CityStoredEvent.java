package com.ms1.ms1.event;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Published when a city has been created or updated (including imports from Open-Meteo).
 * Sent to RabbitMQ as JSON with routing key {@code location.city.stored}.
 *
 * <p>Team contract fields: {@code cityId}, {@code villeId} (same value as {@code cityId}, as
 * text), {@code cityName} and {@code occurredAt} (ISO-8601 UTC). Extra fields are additive
 * only. {@code name} is serialized from the same value as {@code cityName} so existing
 * consumers keep receiving that legacy field without duplicating the data in the record.</p>
 */
public record CityStoredEvent(
        Long cityId,
        String villeId,
        String cityName,
        Instant occurredAt,
        Long openMeteoId,
        String countryCode,
        String timezone,
        BigDecimal latitude,
        BigDecimal longitude
) {
    /** Legacy JSON property kept for existing consumers; derived from {@link #cityName()}. */
    @JsonProperty("name")
    public String name() {
        return cityName;
    }
}
