package com.ms1.ms1.event;

import java.time.Instant;

/**
 * Published when an admin deletes a city.
 *
 * <p>Team contract (§4): the project city identifier is MS1's numeric {@code cities.id}.
 * {@code cityId} carries it as a Long and {@code villeId} carries the exact same value as text
 * (for example {@code "6"}). MS4 uses {@code cityId} to remove favorites and clear
 * {@code defaultLocationId}; MS2/MS3 use the String {@code villeId} (same numeric id). Sent as
 * JSON with routing key {@code location.deleted} on the {@code skycast.events} exchange.</p>
 */
public record LocationDeletedEvent(
        Long cityId,
        String villeId,
        String cityName,
        Instant occurredAt
) {
}
