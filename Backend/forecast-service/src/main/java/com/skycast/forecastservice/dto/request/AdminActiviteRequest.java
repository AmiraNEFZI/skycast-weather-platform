package com.skycast.forecastservice.dto.request;

import com.skycast.forecastservice.enums.TypeActivite;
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
public class AdminActiviteRequest {
    
    @NotBlank(message = "L'ID de la ville est requis")
    private String villeId;
    
    @NotBlank(message = "L'ID de l'utilisateur est requis")
    private String utilisateurId;
    
    private String titre; // Optional title
    
    private String commentaire; // Optional comment
    
    @NotNull(message = "Le type d'activité est requis")
    private TypeActivite type;
    
    @NotNull(message = "La date de l'activité est requise")
    @FutureOrPresent(message = "La date de l'activité ne peut pas être dans le passé")
    private LocalDate dateActivite;
    
    @Min(value = 0, message = "L'heure de début doit être entre 0 et 23")
    @Max(value = 23, message = "L'heure de début doit être entre 0 et 23")
    private Integer heureDebut; // Optional
    
    @Min(value = 1, message = "La durée doit être au moins 1 heure")
    @Max(value = 24, message = "La durée ne peut pas dépasser 24 heures")
    private Integer dureeHeures; // Optional
}
