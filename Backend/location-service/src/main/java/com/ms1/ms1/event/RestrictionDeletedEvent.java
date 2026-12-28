package com.ms1.ms1.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;

/**
 * Water restriction deletion published by MS2 ({@code irrigation-service}) on routing key
 * {@code irrigation.restriction.deleted}.
 *
 * <p>{@code villeId} lets MS1 store a tombstone even when the restriction was never seen before
 * (for example MS1 started after the creation event), preventing a late creation replay from
 * resurrecting a deleted restriction.</p>
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record RestrictionDeletedEvent(
        Long restrictionId,
        String villeId,
        Instant occurredAt
) {
}
