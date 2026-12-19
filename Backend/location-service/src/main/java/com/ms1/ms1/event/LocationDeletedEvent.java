package com.ms1.ms1.event;

import java.time.Instant;

/**
 * Published when an admin deletes a city.
 *
 * <p>Consumers use {@code cityId} (Long) or {@code villeId} (String) depending on their model.
 * MS4 uses {@code cityId} to remove favorites and clear {@code defaultLocationId}; MS2/MS3 use
 * the String {@code villeId} (for example {@code "sfax"}). Sent as JSON with routing key
 * {@code location.deleted} on the {@code skycast.events} exchange.</p>
 */
public record LocationDeletedEvent(
        Long cityId,
        String villeId,
        String cityName,
        Instant occurredAt
) {
}
