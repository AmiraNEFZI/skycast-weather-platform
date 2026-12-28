package tn.esprit.weatherhistory.dto;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDate;

/**
 * Indicateurs agro-climatiques calculés sur une période à partir des observations quotidiennes.
 *
 * <ul>
 *   <li>joursEte : jours avec température maximale >= 25 °C</li>
 *   <li>joursChauds : jours avec température maximale >= 30 °C</li>
 *   <li>joursTresChauds : jours avec température maximale >= 35 °C</li>
 *   <li>nuitsTropicales : jours avec température minimale >= 20 °C</li>
 *   <li>joursGel : jours avec température minimale < 0 °C</li>
 *   <li>joursPluvieux : jours avec précipitations >= 1 mm</li>
 *   <li>joursFortePluie : jours avec précipitations >= 20 mm</li>
 *   <li>joursSecs : jours avec précipitations < 1 mm</li>
 *   <li>plusLongueSecheresseJours : plus longue série de jours consécutifs secs (&lt; 1 mm)</li>
 *   <li>plusLonguePeriodePluvieuseJours : plus longue série de jours consécutifs pluvieux (&gt;= 1 mm)</li>
 *   <li>plusLongueVagueChaleurJours : plus longue série de jours consécutifs avec tempMax &gt;= 35 °C</li>
 *   <li>degresJoursCroissanceBase10 : somme des (tempMoyenne - 10 °C) positifs, base 10 °C</li>
 * </ul>
 *
 * Les jours sans donnée pour une grandeur ne sont comptés ni dans les jours favorables ni dans
 * les jours défavorables, et une date manquante interrompt les séries consécutives.
 */
public record IndicateursClimatiquesResponse(
        String villeId,
        String villeNom,

        @JsonFormat(pattern = "yyyy-MM-dd")
        LocalDate dateDebut,

        @JsonFormat(pattern = "yyyy-MM-dd")
        LocalDate dateFin,

        int nbObservations,

        int joursEte,
        int joursChauds,
        int joursTresChauds,
        int nuitsTropicales,
        int joursGel,

        int joursPluvieux,
        int joursFortePluie,
        int joursSecs,
        int plusLongueSecheresseJours,
        int plusLonguePeriodePluvieuseJours,
        int plusLongueVagueChaleurJours,

        Double degresJoursCroissanceBase10
) {
}
