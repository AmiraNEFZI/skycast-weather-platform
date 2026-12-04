package com.skycast.favoritespreferences.service;

import com.skycast.favoritespreferences.dto.UserPreferencesDTO;
import com.skycast.favoritespreferences.entity.UserPreferences;
import com.skycast.favoritespreferences.repository.UserPreferencesRepository;
import com.skycast.favoritespreferences.security.JwtUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Transactional
public class UserPreferencesService {
    
    private final UserPreferencesRepository preferencesRepository;
    private final JwtUtil jwtUtil;
    
    /**
     * Get user preferences
     * - If preferences don't exist → return defaults (200) without creating
     */
    public UserPreferencesDTO getPreferences() {
        String userId = jwtUtil.getUserIdFromToken();
        return preferencesRepository.findByUserId(userId)
            .map(this::toDTO)
            .orElse(getDefaultPreferences());
    }
    
    /**
     * Update user preferences
     * - Create preferences if they don't exist
     * - Cannot modify defaultCityId via this endpoint (use dedicated endpoint)
     * - defaultCityId must be validated with MS1 if provided during creation
     */
    public UserPreferencesDTO updatePreferences(UserPreferencesDTO dto) {
        String userId = jwtUtil.getUserIdFromToken();
        
        UserPreferences prefs = preferencesRepository.findByUserId(userId)
            .orElse(UserPreferences.builder()
                .userId(userId)
                .temperatureUnit("celsius")
                .windSpeedUnit("kmh")
                .language("fr")
                .theme("light")
                .notificationsEnabled(true)
                .build());
        
        if (dto.getTemperatureUnit() != null) {
            validateTemperatureUnit(dto.getTemperatureUnit());
            prefs.setTemperatureUnit(dto.getTemperatureUnit());
        }
        
        if (dto.getWindSpeedUnit() != null) {
            validateWindSpeedUnit(dto.getWindSpeedUnit());
            prefs.setWindSpeedUnit(dto.getWindSpeedUnit());
        }
        
        if (dto.getLanguage() != null) {
            validateLanguage(dto.getLanguage());
            prefs.setLanguage(dto.getLanguage());
        }
        
        if (dto.getTheme() != null) {
            validateTheme(dto.getTheme());
            prefs.setTheme(dto.getTheme());
        }
        
        if (dto.getNotificationsEnabled() != null) {
            prefs.setNotificationsEnabled(dto.getNotificationsEnabled());
        }
        
        prefs.setUpdatedAt(LocalDateTime.now());
        
        UserPreferences updated = preferencesRepository.save(prefs);
        return toDTO(updated);
    }
    
    /**
     * Set default city (separate endpoint)
     */
    public UserPreferencesDTO setDefaultCity(Long cityId) {
        String userId = jwtUtil.getUserIdFromToken();
        
        UserPreferences prefs = preferencesRepository.findByUserId(userId)
            .orElse(UserPreferences.builder()
                .userId(userId)
                .temperatureUnit("celsius")
                .windSpeedUnit("kmh")
                .language("fr")
                .theme("light")
                .notificationsEnabled(true)
                .build());
        
        prefs.setDefaultCityId(cityId);
        prefs.setUpdatedAt(LocalDateTime.now());
        
        UserPreferences updated = preferencesRepository.save(prefs);
        return toDTO(updated);
    }
    
    /**
     * Reset preferences to defaults
     */
    public void resetPreferences() {
        String userId = jwtUtil.getUserIdFromToken();
        preferencesRepository.deleteById(userId);
    }
    
    /**
     * Admin: Get preferences for a specific user
     */
    public UserPreferencesDTO getPreferencesForUser(String userId) {
        return preferencesRepository.findByUserId(userId)
            .map(this::toDTO)
            .orElse(getDefaultPreferences());
    }
    
    /**
     * Admin: Update preferences for another user
     */
    public UserPreferencesDTO updatePreferencesForUser(String userId, UserPreferencesDTO dto) {
        UserPreferences prefs = preferencesRepository.findByUserId(userId)
            .orElse(UserPreferences.builder()
                .userId(userId)
                .temperatureUnit("celsius")
                .windSpeedUnit("kmh")
                .language("fr")
                .theme("light")
                .notificationsEnabled(true)
                .build());
        
        if (dto.getTemperatureUnit() != null) {
            validateTemperatureUnit(dto.getTemperatureUnit());
            prefs.setTemperatureUnit(dto.getTemperatureUnit());
        }
        
        if (dto.getWindSpeedUnit() != null) {
            validateWindSpeedUnit(dto.getWindSpeedUnit());
            prefs.setWindSpeedUnit(dto.getWindSpeedUnit());
        }
        
        if (dto.getLanguage() != null) {
            validateLanguage(dto.getLanguage());
            prefs.setLanguage(dto.getLanguage());
        }
        
        if (dto.getTheme() != null) {
            validateTheme(dto.getTheme());
            prefs.setTheme(dto.getTheme());
        }
        
        if (dto.getNotificationsEnabled() != null) {
            prefs.setNotificationsEnabled(dto.getNotificationsEnabled());
        }
        
        if (dto.getDefaultCityId() != null) {
            prefs.setDefaultCityId(dto.getDefaultCityId());
        }
        
        prefs.setUpdatedAt(LocalDateTime.now());
        
        UserPreferences updated = preferencesRepository.save(prefs);
        return toDTO(updated);
    }
    
    /**
     * Admin: Reset preferences for another user
     */
    public void resetPreferencesForUser(String userId) {
        preferencesRepository.deleteById(userId);
    }
    
    // Validation helpers
    private void validateTemperatureUnit(String unit) {
        if (!unit.matches("celsius|fahrenheit")) {
            throw new IllegalArgumentException("Invalid temperatureUnit: " + unit);
        }
    }
    
    private void validateWindSpeedUnit(String unit) {
        if (!unit.matches("kmh|ms|mph")) {
            throw new IllegalArgumentException("Invalid windSpeedUnit: " + unit);
        }
    }
    
    private void validateLanguage(String language) {
        if (!language.matches("fr|en|ar")) {
            throw new IllegalArgumentException("Invalid language: " + language);
        }
    }
    
    private void validateTheme(String theme) {
        if (!theme.matches("light|dark")) {
            throw new IllegalArgumentException("Invalid theme: " + theme);
        }
    }
    
    private UserPreferencesDTO toDTO(UserPreferences prefs) {
        return UserPreferencesDTO.builder()
            .temperatureUnit(prefs.getTemperatureUnit())
            .windSpeedUnit(prefs.getWindSpeedUnit())
            .language(prefs.getLanguage())
            .theme(prefs.getTheme())
            .notificationsEnabled(prefs.getNotificationsEnabled())
            .defaultCityId(prefs.getDefaultCityId())
            .updatedAt(prefs.getUpdatedAt())
            .build();
    }
    
    private UserPreferencesDTO getDefaultPreferences() {
        return UserPreferencesDTO.builder()
            .temperatureUnit("celsius")
            .windSpeedUnit("kmh")
            .language("fr")
            .theme("light")
            .notificationsEnabled(true)
            .defaultCityId(null)
            .build();
    }
}
