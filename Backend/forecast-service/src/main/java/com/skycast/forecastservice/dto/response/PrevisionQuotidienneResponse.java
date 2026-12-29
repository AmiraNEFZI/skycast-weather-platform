package com.skycast.forecastservice.dto.response;

import com.skycast.forecastservice.enums.ConditionMeteo;
import com.skycast.forecastservice.enums.SourcePrevision;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
public class PrevisionQuotidienneResponse {
    private String id;
    private String villeId;
    private LocalDate date;
    private Double temperatureMin;
    private Double temperatureMax;
    /** Probabilité maximale de pluie du jour en % – null si non renseignée */
    private Integer probabilitePluie;
    private ConditionMeteo condition;
    private SourcePrevision source;
    private String modifiePar;
    private LocalDateTime modifieLe;
}
