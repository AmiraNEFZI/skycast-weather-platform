package com.ms1.ms1.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Water restriction event published by MS2 ({@code irrigation-service}) on routing keys
 * {@code irrigation.restriction.published} (creation) and {@code irrigation.restriction.updated}
 * (modification, same payload shape).
 *
 * <p>MS1 keys its read model by MS2's {@code restrictionId} and orders events by
 * {@code occurredAt}, so redelivered and out-of-order events are handled idempotently.
 * {@code villeId} normally carries MS1's numeric city id written as text; the legacy slug is
 * accepted as a fallback. {@code villeNom}, {@code userIds} and any future field are ignored
 * (contract: additive fields must not break consumers).</p>
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record RestrictionPublishedEvent(
        Long restrictionId,
        String villeId,
        String villeNom,
        LocalDate dateDebut,
        LocalDate dateFin,
        String motif,
        List<String> userIds,
        Instant occurredAt
) {
}
