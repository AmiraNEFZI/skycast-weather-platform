package tn.esprit.weatherhistory.dto;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDate;

/**
 * Comparaison entre deux périodes (analyse climatique)
 */
public record ComparaisonPeriodesResponse(
        String villeId,
        String villeNom,
        
        PeriodeStats periodeA,
        PeriodeStats periodeB,
        Ecarts ecarts
) {
    public record PeriodeStats(
            @JsonFormat(pattern = "yyyy-MM-dd")
            LocalDate dateDebut,
            
            @JsonFormat(pattern = "yyyy-MM-dd")
            LocalDate dateFin,
            
            Double tempMoyenne,
            Double totalPluieMm,
            Double ventMaxMoyen,
            Integer nbObservations
    ) {}
    
    public record Ecarts(
            Double ecartTempAbsolu,      // B - A en °C
            Double ecartTempPourcent,     // ((B - A) / A) * 100
            Double ecartPluieAbsolu,      // B - A en mm
            Double ecartPluiePourcent,    // ((B - A) / A) * 100
            String interpretation          // "Plus chaud/froid", "Plus sec/humide"
    ) {}
}
