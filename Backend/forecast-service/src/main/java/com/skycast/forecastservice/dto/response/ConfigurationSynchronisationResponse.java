package com.skycast.forecastservice.dto.response;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class ConfigurationSynchronisationResponse {
    private String id;
    private String villeId;
    private Boolean active;
    private Integer frequenceHeures;
    private Integer joursPrevision;
    private LocalDateTime derniereSynchro;
    private String statutDerniereSynchro;
    private String modifiePar;
}
