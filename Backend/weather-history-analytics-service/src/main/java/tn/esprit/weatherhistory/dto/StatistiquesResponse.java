package tn.esprit.weatherhistory.dto;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDate;

/**
 * Statistiques agrégées pour une période
 */
public record StatistiquesResponse(
        String villeId,
        String villeNom,
        
        @JsonFormat(pattern = "yyyy-MM-dd")
        LocalDate dateDebut,
        
        @JsonFormat(pattern = "yyyy-MM-dd")
        LocalDate dateFin,
        
        // Températures
        Double tempMinAbsolue,
        Double tempMaxAbsolue,
        Double tempMoyenne,
        Double ecartTypeTemp,
        
        // Précipitations
        Double totalPluieMm,
        Integer nbJoursPluie,
        
        // Vent
        Double ventMaxAbsolu,
        
        // Jours remarquables
        JourRemarquable jourPlusChaud,
        JourRemarquable jourPlusFroid,
        
        // Métadonnées
        Integer nbObservations
) {
    public record JourRemarquable(
            @JsonFormat(pattern = "yyyy-MM-dd")
            LocalDate date,
            Double temperature,
            String description
    ) {}
}
