package tn.esprit.weatherhistory.dto;

/**
 * Comparaison historique vs météo actuelle (MS3)
 */
public record VsCurrentResponse(
        String villeId,
        String villeNom,
        
        MoyenneHistorique historique,
        MeteoActuelle current,
        Ecart ecart,
        
        String interpretation
) {
    public record MoyenneHistorique(
            String description,           // "Moyenne historique pour le 25 décembre (sur 10 ans)"
            Double tempMoyenne,
            Double tempMin,
            Double tempMax,
            Integer nbAnneesDisponibles
    ) {}
    
    public record MeteoActuelle(
            String source,                // "MS3 (forecast-service)" ou null si indisponible
            Double tempMoyenne,
            Double tempMin,
            Double tempMax,
            String messageIndisponibilite  // Si MS3 injoignable
    ) {}
    
    public record Ecart(
            Double ecartTempMoyenne,      // current - historique en °C
            String tendance                // "Plus chaud que la normale", "Dans la normale", etc.
    ) {}
}
