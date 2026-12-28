package tn.esprit.notificationalert.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;

/**
 * Réponse envoyée par MS5 à MS1 sur la routing key {@code notification.processed}
 * après traitement d'un événement {@code location.deleted}.
 * Contrat commun : cityId, villeId, status, occurredAt.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record NotificationProcessedEvent(
        Long cityId,
        String villeId,
        String status,
        Instant occurredAt) {
}
