package tn.esprit.weatherhistory.dto;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDate;
import java.util.List;

/**
 * Évolution avec granularité (jour/semaine/mois)
 */
public record EvolutionResponse(
        String villeId,
        String villeNom,
        
        @JsonFormat(pattern = "yyyy-MM-dd")
        LocalDate dateDebut,
        
        @JsonFormat(pattern = "yyyy-MM-dd")
        LocalDate dateFin,
        
        Granularite granularite,
        List<PointEvolution> serie
) {
    public enum Granularite {
        DAY, WEEK, MONTH
    }
    
    public record PointEvolution(
            String label,                 // "2024-W52", "2024-12", "2024-12-25"
            
            @JsonFormat(pattern = "yyyy-MM-dd")
            LocalDate dateDebut,
            
            @JsonFormat(pattern = "yyyy-MM-dd")
            LocalDate dateFin,
            
            Double tempMoyenne,
            Double precipitationTotale,
            Double ventMaxMoyen,
            Integer nbObservations
    ) {}
}
