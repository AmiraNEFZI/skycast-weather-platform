package com.skycast.forecastservice.messaging.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Événement publié par MS3 après une synchronisation réussie.
 * Consommé par MS5 (alertes) et MS7 (prévisions).
 * Dates sont Instant sérialisées en ISO-8601 UTC.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class PrevisionsActualiseesEvent {
    private Long cityId;
    private String villeId;
    private String cityName;
    private Instant synchroniseLe;
    private int nombrePrevisionsHoraires;
    private int nombrePrevisionsQuotidiennes;
    private Instant occurredAt;
}
