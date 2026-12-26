package tn.esprit.irrigation.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;

/**
 * Evenement publie par MS1 quand un admin supprime une ville (routing key "location.deleted").
 * Champs du contrat MS1 ; les champs inconnus sont ignores.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record LocationDeletedEvent(
        Long cityId,
        String villeId,
        String cityName,
        Instant occurredAt
) {
}
