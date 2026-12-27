package com.skycast.forecastservice.document;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Document(collection = "historique_synchronisations")
public class HistoriqueSynchronisation {
    
    @Id
    private String id;
    
    private String villeId;
    private String villeNom; // Cached for display
    
    private LocalDateTime dateDebut;
    private LocalDateTime dateFin;
    private Long dureeMs; // Duration in milliseconds
    
    private Boolean succes;
    private String messageErreur;
    
    private Integer nombreHorairesAjoutees;
    private Integer nombreQuotidiennesAjoutees;
    
    private String configurationId; // Reference to ConfigurationSynchronisation
}
