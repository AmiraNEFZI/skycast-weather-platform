package com.skycast.favoritespreferences.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Evenement publie par MS4 quand un utilisateur ajoute une ville favorite.
 * Consomme par MS5 (Notification & Alert).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FavoriteAddedEvent {
    private String favoriteId;
    private String userId;
    private Long cityId;
    private String cityName;
    private String country;
    private Instant occurredAt;
}
