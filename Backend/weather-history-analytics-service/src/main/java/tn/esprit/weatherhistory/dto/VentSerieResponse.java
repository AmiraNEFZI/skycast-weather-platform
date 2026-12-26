package tn.esprit.weatherhistory.dto;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDate;
import java.util.List;

/**
 * Série temporelle du vent
 */
public record VentSerieResponse(
        String villeId,
        String villeNom,
        
        @JsonFormat(pattern = "yyyy-MM-dd")
        LocalDate dateDebut,
        
        @JsonFormat(pattern = "yyyy-MM-dd")
        LocalDate dateFin,
        
        Double ventMaxAbsolu,
        List<PointVent> serie
) {
    public record PointVent(
            @JsonFormat(pattern = "yyyy-MM-dd")
            LocalDate date,
            Double ventMaxKmh
    ) {}
}
