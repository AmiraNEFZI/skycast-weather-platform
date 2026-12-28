package tn.esprit.weatherhistory.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import tn.esprit.weatherhistory.entity.ImportLog;
import tn.esprit.weatherhistory.entity.ImportLog.StatutImport;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Entrée du journal d'imports Open-Meteo (audit et diagnostic).
 */
public record ImportLogResponse(
        Long id,
        String villeId,

        @JsonFormat(pattern = "yyyy-MM-dd")
        LocalDate dateDebut,

        @JsonFormat(pattern = "yyyy-MM-dd")
        LocalDate dateFin,

        Integer nbLignes,
        StatutImport statut,
        String message,

        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'", timezone = "UTC")
        Instant createdAt
) {
    public static ImportLogResponse fromEntity(ImportLog entity) {
        return new ImportLogResponse(
                entity.getId(),
                entity.getVilleId(),
                entity.getDateDebut(),
                entity.getDateFin(),
                entity.getNbLignes(),
                entity.getStatut(),
                entity.getMessage(),
                entity.getCreatedAt()
        );
    }
}
