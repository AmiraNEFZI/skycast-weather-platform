package com.skycast.forecastservice.dto.request;

import com.skycast.forecastservice.enums.StatutModeration;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ModerationRequest {
    
    @NotNull(message = "Le statut de modération est obligatoire")
    private StatutModeration statutModeration;
    
    @Size(max = 500, message = "La note administrative ne peut pas dépasser 500 caractères")
    private String noteAdministrative;
}
