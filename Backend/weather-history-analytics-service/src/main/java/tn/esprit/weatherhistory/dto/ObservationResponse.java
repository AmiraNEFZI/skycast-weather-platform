package tn.esprit.weatherhistory.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import tn.esprit.weatherhistory.entity.ObservationMeteo;
import tn.esprit.weatherhistory.entity.ObservationMeteo.SourceDonnees;

import java.time.Instant;
import java.time.LocalDate;

/**
 * DTO de réponse pour une observation météo
 */
public record ObservationResponse(
        Long id,
        String villeId,
        String villeNom,
        
        @JsonFormat(pattern = "yyyy-MM-dd")
        LocalDate dateObservation,
        
        Double tempMin,
        Double tempMax,
        Double tempMoy,
        Double precipitationMm,
        Double ventMaxKmh,
        Double humiditePct,
        SourceDonnees source,
        
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'", timezone = "UTC")
        Instant createdAt,
        
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'", timezone = "UTC")
        Instant updatedAt
) {
    /**
     * Mapper depuis l'entité
     */
    public static ObservationResponse fromEntity(ObservationMeteo entity) {
        return new ObservationResponse(
                entity.getId(),
                entity.getVilleId(),
                entity.getVilleNom(),
                entity.getDateObservation(),
                entity.getTempMin(),
                entity.getTempMax(),
                entity.getTempMoy(),
                entity.getPrecipitationMm(),
                entity.getVentMaxKmh(),
                entity.getHumiditePct(),
                entity.getSource(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }
}
