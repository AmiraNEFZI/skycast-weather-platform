package com.skycast.favoritespreferences.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class FavoriteDTO {
    
    private String id;  // Changed from Long to String for MongoDB ObjectId

    // Lecture seule : permet a l'admin de savoir a qui appartient le favori
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private String userId;
    
    @NotNull(message = "cityId is required")
    private Long cityId;
    
    private String cityName;
    private String country;
    
    @Size(max = 50, message = "alias must be max 50 characters")
    private String alias;
    
    @NotNull(message = "position is required and must be >= 1")
    private Integer position;
    
    private Boolean isDefault;
    private LocalDateTime createdAt;

    // Lecture seule : mis a jour par l'evenement alert.created de MS5
    private Boolean alertsEnabled;
    private String alertId;
}
