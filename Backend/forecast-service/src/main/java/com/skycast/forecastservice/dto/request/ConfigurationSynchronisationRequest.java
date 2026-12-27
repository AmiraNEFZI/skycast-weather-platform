package com.skycast.forecastservice.dto.request;

import jakarta.validation.constraints.*;
import lombok.Data;

@Data
public class ConfigurationSynchronisationRequest {

    @NotBlank(message = "L'identifiant de la ville est obligatoire")
    private String villeId;

    private Boolean active = true;

    @Min(value = 1,  message = "La fréquence doit être au minimum de 1 heure")
    @Max(value = 24, message = "La fréquence ne peut pas dépasser 24 heures")
    private Integer frequenceHeures = 3;

    @Min(value = 1, message = "Le nombre de jours doit être au minimum de 1")
    @Max(value = 7, message = "Le nombre de jours ne peut pas dépasser 7")
    private Integer joursPrevision = 7;
}
