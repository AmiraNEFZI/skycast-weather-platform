package com.skycast.favoritespreferences.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Document(collection = "favorites")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Favorite {
    
    @Id
    private String id; // MongoDB ObjectId as String
    
    @NotBlank(message = "userId is required")
    @Indexed
    private String userId; // from JWT sub
    
    @NotNull(message = "cityId is required")
    private Long cityId; // logical reference to MS1
    
    private String cityName; // copy from MS1 (optional)
    
    private String country; // copy from MS1 (optional)
    
    @Size(max = 50, message = "alias must be max 50 characters")
    private String alias;
    
    @NotNull(message = "position is required and must be >= 1")
    private Integer position; // >= 1, ordre d'affichage
    
    private Boolean isDefault = false; // only one true per user
    
    private LocalDateTime createdAt;

    // Rempli de facon asynchrone quand MS5 publie "alert.created"
    @Builder.Default
    private Boolean alertsEnabled = false;

    private String alertId; // reference logique vers l'alerte creee par MS5

    @org.springframework.data.mongodb.core.mapping.Field("_class")
    private String className = this.getClass().getName();
    
    public void prePersist() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}
