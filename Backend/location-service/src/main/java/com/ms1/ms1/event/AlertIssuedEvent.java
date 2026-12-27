package com.ms1.ms1.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;

/**
 * Alert event published by MS5 (notifications/alerts) on routing key {@code alert.issued}
 * when an alert becomes active for a SkyCast city.
 *
 * <p>Team contract: the project city identifier is MS1's numeric {@code cities.id}. MS5 sends
 * it as {@code cityId} (Long) and/or the same value as text in {@code villeId} (for example
 * {@code "6"}). Unknown fields are ignored so MS5 can add fields without breaking MS1
 * (contract A3 rule 5). {@code cityName} is informational only: MS1 uses its own catalogue
 * name when exposing the alert.</p>
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record AlertIssuedEvent(
        Long alertId,
        Long cityId,
        String villeId,
        String cityName,
        String alertType,
        String severity,
        String title,
        String message,
        Instant occurredAt
) {
}
