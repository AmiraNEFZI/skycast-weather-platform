package com.skycast.forecastservice.dto.request;

import com.skycast.forecastservice.enums.ConditionMeteo;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.time.LocalDate;

@Data
public class PrevisionQuotidienneRequest {

    @NotBlank(message = "L'identifiant de la ville est obligatoire")
    private String villeId;

    @NotNull(message = "La date est obligatoire")
    private LocalDate date;

    @NotNull(message = "La température minimale est obligatoire")
    @DecimalMin(value = "-90.0", message = "Température minimale : -90 °C")
    @DecimalMax(value = "60.0",  message = "Température maximale : 60 °C")
    private Double temperatureMin;

    @NotNull(message = "La température maximale est obligatoire")
    @DecimalMin(value = "-90.0", message = "Température minimale : -90 °C")
    @DecimalMax(value = "60.0",  message = "Température maximale : 60 °C")
    private Double temperatureMax;

    @NotNull(message = "La condition météo est obligatoire")
    private ConditionMeteo condition;
}
