package com.skycast.favoritespreferences.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Événement "alert.issued" publié par MS5 après émission d'une alerte publique
 * pour une ville. Consommé par MS4 pour marquer les favoris de cette ville.
 * Les champs mirrornt AlertIssuedEvent de MS5 (contrat commun skycast.events).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AlertCreatedEvent {
    private String alertId;
    private Long cityId;
    private String villeId;
    private String cityName;
    private String alertType;
    private String severity;
    private String title;
    private String message;
    private Instant occurredAt;
}
