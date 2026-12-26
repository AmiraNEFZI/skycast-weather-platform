package com.skycast.favoritespreferences.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Evenement publie par MS5 apres avoir cree une alerte pour une ville favorite.
 * Consomme par MS4, qui marque le favori comme "alertes activees".
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AlertCreatedEvent {
    private String alertId;
    private String favoriteId;
    private String userId;
    private String cityName;
    private String alertType;
    private String message;
    private Instant createdAt;
}
