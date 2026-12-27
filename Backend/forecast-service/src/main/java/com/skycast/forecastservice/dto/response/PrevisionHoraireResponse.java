package com.skycast.forecastservice.dto.response;

import com.skycast.forecastservice.enums.ConditionMeteo;
import com.skycast.forecastservice.enums.SourcePrevision;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class PrevisionHoraireResponse {
    private String id;
    private String villeId;
    private LocalDateTime dateHeure;
    private Double temperature;
    private Integer probabilitePluie;
    private ConditionMeteo condition;
    private SourcePrevision source;
    private String modifiePar;
    private LocalDateTime modifieLe;
}
