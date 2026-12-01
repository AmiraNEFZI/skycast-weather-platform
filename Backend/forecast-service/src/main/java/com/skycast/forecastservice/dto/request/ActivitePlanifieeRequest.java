package com.skycast.forecastservice.dto.request;

import com.skycast.forecastservice.enums.TypeActivite;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.time.LocalDate;

@Data
public class ActivitePlanifieeRequest {

    @NotBlank(message = "L'identifiant de la ville est obligatoire")
    private String villeId;

    @NotBlank(message = "Le titre est obligatoire")
    @Size(max = 80, message = "Le titre ne peut pas dépasser 80 caractères")
    private String titre;

    @NotNull(message = "Le type d'activité est obligatoire")
    private TypeActivite typeActivite;

    @NotNull(message = "La date de l'activité est obligatoire")
    private LocalDate dateActivite;

    @Size(max = 280, message = "Le commentaire ne peut pas dépasser 280 caractères")
    private String commentaire;
}
