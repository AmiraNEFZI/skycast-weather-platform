package tn.esprit.weatherhistory.client.dto;

import java.time.LocalDate;

/**
 * DTO de météo actuelle depuis MS3 (forecast-service)
 * HYPOTHÈSE sur la structure - à confirmer avec Ilef
 */
public record CurrentWeatherDto(
        String villeId,
        LocalDate date,
        Double tempMin,
        Double tempMax,
        Double tempMoy
) {}
