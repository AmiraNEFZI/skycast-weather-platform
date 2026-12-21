package tn.esprit.irrigation.client.dto;

/**
 * DTO représentant une prévision horaire de MS3 (forecast-service).
 * JSON EXACT : {"id":..., "villeId":..., "dateHeure":"2026-12-20T15:00:00", 
 *               "temperature":18.5, "probabilitePluie":60, "condition":"Nuageux"}
 * dateHeure en String ISO pour tolérer formats variés sans casser le décodage.
 */
public record PrevisionHoraireDto(
        String id,
        String villeId,
        String dateHeure,  // ISO String, ex: "2026-12-20T15:00:00"
        Double temperature,
        Integer probabilitePluie,
        String condition
) {}
