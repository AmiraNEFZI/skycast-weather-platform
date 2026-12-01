package com.skycast.forecastservice.messaging.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Événement publié par MS3 après une synchronisation réussie.
 * Consommé par MS5 – Alertes et notifications.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PrevisionsActualiseesEvent {
    private String villeId;
    private LocalDateTime synchroniseLe;
    private int nombrePrevisionsHoraires;
    private int nombrePrevisionsQuotidiennes;
}
