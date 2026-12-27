package com.ms1.ms1.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;

/**
 * Alert lifecycle event published by MS5 on routing key {@code alert.cancelled} when a
 * previously issued city alert is no longer active.
 *
 * <p>MS1 keys alert state by {@code alertId}; {@code occurredAt} orders events so a stale
 * replay cannot overwrite a newer state. Unknown fields are ignored (contract A3 rule 5).</p>
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record AlertCancelledEvent(
        Long alertId,
        Long cityId,
        String villeId,
        String reason,
        Instant occurredAt
) {
}
