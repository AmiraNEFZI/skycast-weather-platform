package com.skycast.forecastservice.dto.response;

import com.skycast.forecastservice.enums.TypeActivite;
import com.skycast.forecastservice.enums.VerdictActivite;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
public class ActivitePlanifieeResponse {
    private String id;
    private String villeId;
    private String villeNom; // Nom de la ville depuis MS1
    private String titre;
    private TypeActivite typeActivite;
    private LocalDate dateActivite;
    private VerdictActivite verdict;
    private String resume;
    private String commentaire;
    private LocalDateTime creeLe;
    private LocalDateTime modifieLe;
}
