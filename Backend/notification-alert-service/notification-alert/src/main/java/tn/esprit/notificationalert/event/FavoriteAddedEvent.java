package tn.esprit.notificationalert.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;

@JsonIgnoreProperties(ignoreUnknown = true)
public record FavoriteAddedEvent(
        String favoriteId,
        String userId,
        Long cityId,
        String cityName,
        String country,
        Instant occurredAt
) {
}