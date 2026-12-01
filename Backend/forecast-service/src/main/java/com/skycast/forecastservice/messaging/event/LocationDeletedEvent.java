package com.skycast.forecastservice.messaging.event;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Événement reçu depuis MS1 lorsqu'une ville est supprimée.
 * MS3 supprime toutes les données liées à cette ville.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class LocationDeletedEvent {
    private String villeId;
}
