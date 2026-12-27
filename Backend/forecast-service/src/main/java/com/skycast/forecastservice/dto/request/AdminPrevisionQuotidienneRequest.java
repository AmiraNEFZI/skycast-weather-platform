package com.skycast.forecastservice.dto.request;

import com.skycast.forecastservice.enums.ConditionMeteo;
import com.skycast.forecastservice.enums.SourcePrevision;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminPrevisionQuotidienneRequest {
    
    @NotBlank(message = "L'ID de la ville est requis")
    private String villeId;
    
    @NotNull(message = "La date est requise")
    private LocalDate date;
    
    @NotNull(message = "La température minimale est requise")
    private Double temperatureMin;
    
    @NotNull(message = "La température maximale est requise")
    private Double temperatureMax;
    
    @NotNull(message = "La probabilité de pluie est requise")
    @Min(value = 0, message = "La probabilité de pluie doit être entre 0 et 100")
    @Max(value = 100, message = "La probabilité de pluie doit être entre 0 et 100")
    private Integer probabilitePluie;
    
    @NotNull(message = "La condition météo est requise")
    private ConditionMeteo condition;
    
    @NotNull(message = "La source est requise")
    private SourcePrevision source;
    
    private Double vitesseVentMax;
    private Integer humiditeMoyenne;
    
    @AssertTrue(message = "La température minimale doit être inférieure ou égale à la température maximale")
    public boolean isTemperatureRangeValid() {
        if (temperatureMin == null || temperatureMax == null) {
            return true; // Will be caught by @NotNull
        }
        return temperatureMin <= temperatureMax;
    }
}
