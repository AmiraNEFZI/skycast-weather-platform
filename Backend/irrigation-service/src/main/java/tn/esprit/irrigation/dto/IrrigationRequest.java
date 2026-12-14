package tn.esprit.irrigation.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record IrrigationRequest(
        @NotNull(message = "dateIrrigation est obligatoire")
        LocalDate dateIrrigation,
        
        @NotNull(message = "dureeH est obligatoire")
        @DecimalMin(value = "0.1", message = "dureeH doit être entre 0.1 et 24")
        @DecimalMax(value = "24", message = "dureeH doit être entre 0.1 et 24")
        Double dureeH
) {}
