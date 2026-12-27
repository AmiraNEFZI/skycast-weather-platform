package tn.esprit.notificationalert.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AlertCancelledEvent(
        Long alertId,
        Long cityId,
        String villeId,
        String reason,
        Instant occurredAt) {
}
