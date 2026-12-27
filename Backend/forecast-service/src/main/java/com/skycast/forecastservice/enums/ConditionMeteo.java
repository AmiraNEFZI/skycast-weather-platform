package com.skycast.forecastservice.enums;

/**
 * Conditions météo supportées par SkyCast.
 * Mappées depuis les weather codes Open-Meteo (WMO).
 */
public enum ConditionMeteo {
    ENSOLEILLE,              // Clear sky (code 0)
    PARTIELLEMENT_NUAGEUX,   // Partly cloudy (codes 1-2)
    NUAGEUX,                 // Overcast (code 3)
    BROUILLARD,              // Fog (codes 45, 48)
    BRUINE,                  // Drizzle (codes 51-57)
    PLUIE,                   // Rain (codes 61-67, 80-82)
    NEIGE,                   // Snow (codes 71-77, 85-86)
    ORAGE                    // Thunderstorm (codes 95-99)
}
