package com.skycast.forecastservice.dto.response;

import com.skycast.forecastservice.enums.StatutModeration;
import com.skycast.forecastservice.enums.TypeActivite;
import com.skycast.forecastservice.enums.VerdictActivite;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminActiviteDto {
    
    private String id;
    private String villeId;
    private String villeNom; // From MS1
    private String utilisateurId;
    private String utilisateurNom; // If available
    
    private String titre; // Activity title
    private String commentaire; // Activity comment
    
    private TypeActivite type;
    private LocalDate dateActivite;
    private Integer heureDebut;
    private Integer dureeHeures;
    
    private VerdictActivite verdict;
    private String raisonVerdict;
    
    // Champs de modération
    private StatutModeration statutModeration;
    private String noteAdministrative;
    private String adminModerateur;
    private LocalDateTime dateModerationAdmin;
    
    private LocalDateTime dateCreation;
    private LocalDateTime dateModification;
    
    // For admin edit tracking
    private String dernierModificateurId;
}
