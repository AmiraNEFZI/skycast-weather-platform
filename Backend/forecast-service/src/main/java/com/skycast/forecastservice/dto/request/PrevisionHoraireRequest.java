package com.skycast.forecastservice.dto.request;

import com.skycast.forecastservice.enums.ConditionMeteo;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class PrevisionHoraireRequest {

    @NotBlank(message = "L'identifiant de la ville est obligatoire")
    private String villeId;

    @NotNull(message = "La date/heure est obligatoire")
    private LocalDateTime dateHeure;

    @NotNull(message = "La température est obligatoire")
    @DecimalMin(value = "-90.0", message = "Température minimale : -90 °C")
    @DecimalMax(value = "60.0",  message = "Température maximale : 60 °C")
    private Double temperature;

    @NotNull(message = "La probabilité de pluie est obligatoire")
    @Min(value = 0,   message = "Probabilité de pluie minimale : 0 %")
    @Max(value = 100, message = "Probabilité de pluie maximale : 100 %")
    private Integer probabilitePluie;

    @NotNull(message = "La condition météo est obligatoire")
    private ConditionMeteo condition;
}
