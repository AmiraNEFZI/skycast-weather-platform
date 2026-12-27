package com.skycast.forecastservice.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminStatisticsDto {
    
    // Global totals
    private TotalsDto totaux;
    
    // Breakdowns
    private List<ActiviteParTypeDto> activitesParType;
    private List<ActiviteParVerdictDto> activitesParVerdict;
    private List<ActiviteParVilleDto> activitesParVille;
    private List<PrevisionParVilleDto> previsionsParVille;
    private List<PrevisionParSourceDto> previsionsParSource;
    private List<PrevisionParConditionDto> previsionsParCondition;
    
    // Synchronization stats
    private SynchronisationStatsDto synchronisation;
    
    // Recent events feed
    private List<EvenementRecentDto> evenementsRecents;
    
    // Period comparison
    private ComparisonDto comparaison;
    
    private LocalDateTime dateMiseAJour;
    
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class TotalsDto {
        private Long previsionsHoraires;
        private Long previsionsQuotidiennes;
        private Long activites;
        private Long configurationsActives;
        private Long utilisateursDistincts;
    }
    
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ActiviteParTypeDto {
        private String type;
        private Long count;
    }
    
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ActiviteParVerdictDto {
        private String verdict;
        private Long count;
    }
    
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ActiviteParVilleDto {
        private String villeId;
        private String villeNom;
        private Long count;
    }
    
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class PrevisionParVilleDto {
        private String villeId;
        private String villeNom;
        private Long countHoraires;
        private Long countQuotidiennes;
    }
    
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class PrevisionParSourceDto {
        private String source;
        private Long count;
    }
    
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class PrevisionParConditionDto {
        private String condition;
        private Long count;
    }
    
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class SynchronisationStatsDto {
        private Double tauxSucces; // Success rate percentage
        private Long totalSyncs;
        private Long syncsReussies;
        private Long syncsEchouees;
        private List<DerniereSyncParVilleDto> dernieresSyncs;
        private List<HistoriqueSynchronisationDto> echecsRecents;
    }
    
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class DerniereSyncParVilleDto {
        private String villeId;
        private String villeNom;
        private LocalDateTime dernierSync;
        private LocalDateTime prochainSync;
        private Boolean dernierSucces;
        private Long dureeMs;
    }
    
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class HistoriqueSynchronisationDto {
        private String id;
        private String villeId;
        private String villeNom;
        private LocalDateTime dateDebut;
        private Boolean succes;
        private String messageErreur;
    }
    
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class EvenementRecentDto {
        private String type; // CREATION, MODIFICATION, SYNCHRONISATION
        private String entite; // ACTIVITE, PREVISION_HORAIRE, PREVISION_QUOTIDIENNE
        private String description;
        private LocalDateTime date;
        private String utilisateur;
    }
    
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ComparisonDto {
        private PeriodDataDto periodeActuelle;
        private PeriodDataDto periodePrecedente;
        private TrendDto tendances;
    }
    
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class PeriodDataDto {
        private Long activites;
        private Long previsionsHoraires;
        private Long previsionsQuotidiennes;
        private Long synchronisations;
    }
    
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class TrendDto {
        private Double activitesEvolution; // Percentage change
        private Double previsionsHorairesEvolution;
        private Double previsionsQuotidiennesEvolution;
        private Double synchronisationsEvolution;
    }
}
