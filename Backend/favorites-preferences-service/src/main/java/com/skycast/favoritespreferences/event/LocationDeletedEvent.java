package com.skycast.favoritespreferences.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;

/**
 * Evenement publie par MS1 quand un admin supprime une ville (routing key "location.deleted").
 * Champs du contrat MS1_CONSUMER_CONTRACT.md ; un champ inconnu est ignore.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record LocationDeletedEvent(
        Long cityId,
        String villeId,
        String cityName,
        Instant occurredAt
) {
}
