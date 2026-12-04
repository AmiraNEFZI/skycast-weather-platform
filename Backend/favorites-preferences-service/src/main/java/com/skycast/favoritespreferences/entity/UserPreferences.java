package com.skycast.favoritespreferences.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Document(collection = "user_preferences")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserPreferences {
    
    @Id
    @NotBlank(message = "userId is required")
    private String userId; // from JWT sub - also serves as _id (no @Indexed(unique = true))
    
    private String temperatureUnit = "celsius"; // celsius, fahrenheit
    
    private String windSpeedUnit = "kmh"; // kmh, ms, mph
    
    private String language = "fr"; // fr, en, ar
    
    private String theme = "light"; // light, dark
    
    private Boolean notificationsEnabled = true;
    
    private Long defaultCityId; // nullable, logical reference to MS1
    
    private LocalDateTime updatedAt;
    
    public void preUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
