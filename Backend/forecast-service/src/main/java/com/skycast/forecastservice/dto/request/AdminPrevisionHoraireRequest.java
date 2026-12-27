package com.skycast.forecastservice.dto.request;

import com.skycast.forecastservice.enums.ConditionMeteo;
import com.skycast.forecastservice.enums.SourcePrevision;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminPrevisionHoraireRequest {
    
    @NotBlank(message = "L'ID de la ville est requis")
    private String villeId;
    
    @NotNull(message = "La date/heure est requise")
    private LocalDateTime dateHeure;
    
    @NotNull(message = "La température est requise")
    private Double temperature;
    
    private Double temperatureMin;
    
    private Double temperatureMax;
    
    @NotNull(message = "La probabilité de pluie est requise")
    @Min(value = 0, message = "La probabilité de pluie doit être entre 0 et 100")
    @Max(value = 100, message = "La probabilité de pluie doit être entre 0 et 100")
    private Integer probabilitePluie;
    
    @NotNull(message = "La condition météo est requise")
    private ConditionMeteo condition;
    
    @NotNull(message = "La source est requise")
    private SourcePrevision source;
    
    private Double vitesseVent;
    private Integer humidite;
}
