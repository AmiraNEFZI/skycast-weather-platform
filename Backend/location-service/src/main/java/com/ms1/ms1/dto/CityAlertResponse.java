package com.ms1.ms1.dto;

import com.ms1.ms1.model.CityAlert;

import java.time.Instant;

/**
 * Active alert attached to a city, as mirrored from MS5's RabbitMQ events.
 *
 * <p>This is a read-only view (no MS5 write operations are exposed). {@code alertId} is MS5's
 * identifier, {@code cityId} is MS1's numeric city identifier and {@code villeId} is that same
 * identifier written as text (team contract A4). {@code cityName} comes from MS1's own
 * catalogue, never from the event payload.</p>
 */
public record CityAlertResponse(
        Long alertId,
        Long cityId,
        String villeId,
        String cityName,
        String alertType,
        String severity,
        String title,
        String message,
        Instant occurredAt,
        String status
) {
    public static CityAlertResponse from(CityAlert alert, String cityName) {
        return new CityAlertResponse(
                alert.getAlertId(),
                alert.getCityId(),
                String.valueOf(alert.getCityId()),
                cityName,
                alert.getAlertType(),
                alert.getSeverity(),
                alert.getTitle(),
                alert.getMessage(),
                alert.getOccurredAt(),
                alert.getStatus().name()
        );
    }
}
