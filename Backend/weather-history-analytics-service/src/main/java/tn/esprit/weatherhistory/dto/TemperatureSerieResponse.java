package tn.esprit.weatherhistory.dto;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDate;
import java.util.List;

/**
 * Série temporelle des températures (pour graphiques)
 */
public record TemperatureSerieResponse(
        String villeId,
        String villeNom,
        
        @JsonFormat(pattern = "yyyy-MM-dd")
        LocalDate dateDebut,
        
        @JsonFormat(pattern = "yyyy-MM-dd")
        LocalDate dateFin,
        
        List<PointTemperature> serie
) {
    public record PointTemperature(
            @JsonFormat(pattern = "yyyy-MM-dd")
            LocalDate date,
            Double tempMin,
            Double tempMax,
            Double tempMoy
    ) {}
}
