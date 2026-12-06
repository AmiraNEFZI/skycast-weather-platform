package com.skycast.favoritespreferences.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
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
public class UserPreferencesDTO {
    
    private String temperatureUnit;    // celsius, fahrenheit
    private String windSpeedUnit;      // kmh, ms, mph
    private String language;           // fr, en, ar
    private String theme;              // light, dark
    private Boolean notificationsEnabled;
    private Long defaultCityId;        // nullable
    private LocalDateTime updatedAt;
}
