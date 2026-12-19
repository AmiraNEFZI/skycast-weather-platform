package com.ms1.ms1.event;

import java.math.BigDecimal;

/**
 * Published when a city has been created or updated (including imports from Open-Meteo).
 * Sent to RabbitMQ as JSON with routing key {@code location.city.stored}.
 */
public record CityStoredEvent(
        Long cityId,
        String villeId,
        Long openMeteoId,
        String name,
        String countryCode,
        String timezone,
        BigDecimal latitude,
        BigDecimal longitude
) {
}
