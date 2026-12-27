package tn.esprit.weatherhistory.dto;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDate;
import java.util.List;

/**
 * Série temporelle des précipitations
 */
public record PluieSerieResponse(
        String villeId,
        String villeNom,
        
        @JsonFormat(pattern = "yyyy-MM-dd")
        LocalDate dateDebut,
        
        @JsonFormat(pattern = "yyyy-MM-dd")
        LocalDate dateFin,
        
        Double cumulTotalMm,
        Integer nbJoursPluie,
        List<PointPluie> serie
) {
    public record PointPluie(
            @JsonFormat(pattern = "yyyy-MM-dd")
            LocalDate date,
            Double precipitationMm
    ) {}
}
