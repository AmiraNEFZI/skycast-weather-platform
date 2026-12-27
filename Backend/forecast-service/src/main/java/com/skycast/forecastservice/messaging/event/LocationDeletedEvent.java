package com.skycast.forecastservice.messaging.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Événement reçu depuis MS1 lorsqu'une ville est supprimée.
 * MS3 supprime toutes les données liées à cette ville.
 * Contrat: Inclut cityId (Long) ET villeId (String) pour compatibilité.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class LocationDeletedEvent {
    private Long cityId;
    private String villeId;
    private String cityName;
    private Instant occurredAt;
}
