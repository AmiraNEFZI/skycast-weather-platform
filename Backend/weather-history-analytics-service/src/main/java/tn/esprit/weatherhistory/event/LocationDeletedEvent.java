package tn.esprit.weatherhistory.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;

/**
 * Événement MS1 location.deleted (exchange skycast.events, routing key location.deleted).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record LocationDeletedEvent(
        Long cityId,
        String villeId,
        String cityName,
        Instant occurredAt
) {
}
