package com.skycast.favoritespreferences.controller;

import com.skycast.favoritespreferences.dto.UserPreferencesDTO;
import com.skycast.favoritespreferences.service.UserPreferencesService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * User Preferences API
 * Routes: /api/users/me/preferences
 */
@RestController
@RequestMapping("/users/me/preferences")
@RequiredArgsConstructor
@Tag(name = "Preferences", description = "Gestion des préférences")
public class UserPreferencesController {
    
    private final UserPreferencesService userPreferencesService;
    
    /**
     * GET /api/users/me/preferences
     * Get user preferences
     * Returns 200 with defaults if preferences not created yet
     */
    @Operation(summary = "Récupérer les préférences")
    @GetMapping
    public ResponseEntity<UserPreferencesDTO> getPreferences() {
        UserPreferencesDTO preferences = userPreferencesService.getPreferences();
        return ResponseEntity.ok(preferences);
    }
    
    /**
     * PUT /api/users/me/preferences
     * Update user preferences
     * Creates preferences if they don't exist
     * Returns 200
     */
    @PutMapping
    public ResponseEntity<UserPreferencesDTO> updatePreferences(
            @Valid @RequestBody UserPreferencesDTO dto) {
        UserPreferencesDTO updated = userPreferencesService.updatePreferences(dto);
        return ResponseEntity.ok(updated);
    }
    
    /**
     * DELETE /api/users/me/preferences
     * Reset preferences to defaults
     * Returns 200
     */
    @DeleteMapping
    public ResponseEntity<Void> resetPreferences() {
        userPreferencesService.resetPreferences();
        return ResponseEntity.ok().build();
    }
}
