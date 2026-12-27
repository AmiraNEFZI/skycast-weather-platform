package com.skycast.forecastservice.messaging.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Événement publié par MS1 (Location Service) quand une ville est créée/stockée.
 * Reçu sur l'exchange skycast.events avec routing key "location.city.stored".
 * Utilisé pour créer automatiquement les configurations de synchronisation dans MS3.
 * 
 * Contrat: Les deux identifiants (cityId et villeId) doivent être présents.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class LocationCityStoredEvent {
    
    private Long cityId;
    private String villeId;
    private String cityName;
    private String country;
    private Instant occurredAt;
}
