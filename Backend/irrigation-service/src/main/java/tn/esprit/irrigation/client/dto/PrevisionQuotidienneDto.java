package tn.esprit.irrigation.client.dto;

/**
 * DTO représentant une prévision quotidienne de MS3 (forecast-service).
 * JSON : {"id":..., "villeId":..., "date":"2026-12-29", "temperatureMin":...,
 *         "temperatureMax":..., "probabilitePluie":35, "condition":"PLUIE", ...}
 * date en String ISO (jour) et champs non utilisés absents : le décodage reste tolérant.
 */
public record PrevisionQuotidienneDto(
        String id,
        String villeId,
        String date,  // ISO String, ex: "2026-12-29"
        Double temperatureMin,
        Double temperatureMax,
        Integer probabilitePluie,
        String condition
) {}
