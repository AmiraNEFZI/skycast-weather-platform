package tn.esprit.weatherhistory.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import tn.esprit.weatherhistory.entity.ImportLog.StatutImport;

import java.time.Instant;

/**
 * Résultat d'un import de données historiques
 */
public record ImportResponse(
        Long importLogId,
        String villeId,
        String villeNom,
        Integer nbLignesImportees,
        StatutImport statut,
        String message,
        
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'", timezone = "UTC")
        Instant importeA
) {}
