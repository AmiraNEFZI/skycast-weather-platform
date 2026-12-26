package tn.esprit.weatherhistory.client.dto;

/**
 * Réponse de l'API Open-Meteo Archive
 * Les tableaux ont la même taille (1 élément par jour)
 * Les valeurs peuvent être null si données manquantes
 */
public record OpenMeteoArchiveResponse(
        String[] time,                    // ["2024-01-01", "2024-01-02", ...]
        String[] temperatureMin,          // En °C
        String[] temperatureMax,
        String[] temperatureMean,
        String[] precipitationSum,        // En mm
        String[] windSpeedMax             // En km/h
) {
    /**
     * Nombre de jours dans la réponse
     */
    public int size() {
        return time != null ? time.length : 0;
    }
}
