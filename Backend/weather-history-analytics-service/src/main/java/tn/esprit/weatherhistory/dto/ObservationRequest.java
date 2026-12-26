package tn.esprit.weatherhistory.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.*;
import tn.esprit.weatherhistory.entity.ObservationMeteo.SourceDonnees;

import java.time.LocalDate;

/**
 * DTO pour créer ou modifier une observation météo
 */
public record ObservationRequest(
        
        @NotBlank(message = "L'identifiant de ville est obligatoire")
        @Size(max = 20, message = "L'identifiant de ville ne peut pas dépasser 20 caractères")
        String villeId,
        
        @Size(max = 120, message = "Le nom de ville ne peut pas dépasser 120 caractères")
        String villeNom,
        
        @NotNull(message = "La date d'observation est obligatoire")
        @PastOrPresent(message = "La date d'observation ne peut pas être dans le futur")
        @JsonFormat(pattern = "yyyy-MM-dd")
        LocalDate dateObservation,
        
        @DecimalMin(value = "-90.0", message = "La température minimale doit être >= -90°C")
        @DecimalMax(value = "60.0", message = "La température minimale doit être <= 60°C")
        Double tempMin,
        
        @DecimalMin(value = "-90.0", message = "La température maximale doit être >= -90°C")
        @DecimalMax(value = "60.0", message = "La température maximale doit être <= 60°C")
        Double tempMax,
        
        @DecimalMin(value = "-90.0", message = "La température moyenne doit être >= -90°C")
        @DecimalMax(value = "60.0", message = "La température moyenne doit être <= 60°C")
        Double tempMoy,
        
        @DecimalMin(value = "0.0", message = "Les précipitations doivent être >= 0 mm")
        @DecimalMax(value = "2000.0", message = "Les précipitations doivent être <= 2000 mm")
        Double precipitationMm,
        
        @DecimalMin(value = "0.0", message = "Le vent doit être >= 0 km/h")
        @DecimalMax(value = "500.0", message = "Le vent doit être <= 500 km/h")
        Double ventMaxKmh,
        
        @DecimalMin(value = "0.0", message = "L'humidité doit être >= 0%")
        @DecimalMax(value = "100.0", message = "L'humidité doit être <= 100%")
        Double humiditePct,
        
        @NotNull(message = "La source des données est obligatoire")
        SourceDonnees source
) {
    /**
     * Validation métier : tempMin <= tempMax si les deux sont présentes
     */
    public boolean isTemperatureCoherent() {
        if (tempMin != null && tempMax != null) {
            return tempMin <= tempMax;
        }
        return true;
    }
}
