package tn.esprit.irrigation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record RestrictionRequest(
        @NotBlank(message = "villeId est obligatoire")
        String villeId,
        
        // Optionnel : nom de la ville fourni par le frontend (utilisé si MS1 désactivé)
        String villeNom,
        
        @NotNull(message = "dateDebut est obligatoire")
        LocalDate dateDebut,
        
        @NotNull(message = "dateFin est obligatoire")
        LocalDate dateFin,
        
        @NotBlank(message = "motif est obligatoire")
        @Size(max = 200, message = "motif ne peut dépasser 200 caractères")
        String motif
) {}
