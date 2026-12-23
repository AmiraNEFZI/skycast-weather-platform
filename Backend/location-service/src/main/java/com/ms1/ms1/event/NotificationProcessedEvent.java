package com.ms1.ms1.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;

/**
 * Reply published by MS5 on routing key {@code notification.processed} after MS5 handled a
 * {@code location.deleted} event.
 *
 * <p>Team contract (§2): fields are {@code cityId}, {@code villeId}, {@code status} and
 * {@code occurredAt}. Unknown fields are ignored so MS5 can add fields without breaking MS1
 * (contract §3 rule 5). MS1 currently has no persistent side effect for this reply, so handling
 * it is naturally idempotent (contract §3 rule 8).</p>
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record NotificationProcessedEvent(
        Long cityId,
        String villeId,
        String status,
        Instant occurredAt
) {
}
