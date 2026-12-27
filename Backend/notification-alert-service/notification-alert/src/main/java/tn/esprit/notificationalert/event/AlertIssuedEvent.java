package tn.esprit.notificationalert.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AlertIssuedEvent(
        Long alertId,
        Long cityId,
        String villeId,
        String cityName,
        String alertType,
        String severity,
        String title,
        String message,
        Instant occurredAt) {
}
