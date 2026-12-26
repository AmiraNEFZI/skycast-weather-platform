package com.skycast.favoritespreferences.controller;

import com.skycast.favoritespreferences.dto.FavoriteDTO;
import com.skycast.favoritespreferences.dto.UserPreferencesDTO;
import com.skycast.favoritespreferences.service.FavoriteService;
import com.skycast.favoritespreferences.service.UserPreferencesService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

/**
 * Admin API
 * Routes: /api/admin/...
 * Requires ROLE_ADMIN
 */
@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {
    
    private final FavoriteService favoriteService;
    private final UserPreferencesService userPreferencesService;
    
    // ===================== FAVORITES ADMIN ENDPOINTS =====================
    
    /**
     * GET /api/admin/favorites?userId=&cityId=&page=0&size=20
     * List all favorites (with optional filters)
     */
    @GetMapping("/favorites")
    public ResponseEntity<List<FavoriteDTO>> getAllFavorites(
            @RequestParam(required = false) String userId,
            @RequestParam(required = false) Long cityId) {
        List<FavoriteDTO> favorites = favoriteService.getAllFavorites(userId, cityId);
        return ResponseEntity.ok(favorites);
    }
    
    /**
     * POST /api/admin/users/{userId}/favorites
     * Create a favorite for another user
     * Returns 201
     */
    @PostMapping("/users/{userId}/favorites")
    public ResponseEntity<FavoriteDTO> createFavoriteForUser(
            @PathVariable String userId,
            @Valid @RequestBody FavoriteDTO dto) {
        FavoriteDTO created = favoriteService.createFavoriteForUser(userId, dto);
        return ResponseEntity
            .created(URI.create("/api/admin/users/" + userId + "/favorites/" + created.getId()))
            .body(created);
    }
    
    /**
     * GET /api/admin/users/{userId}/favorites
     * Get all favorites for a user
     */
    @GetMapping("/users/{userId}/favorites")
    public ResponseEntity<List<FavoriteDTO>> getFavoritesForUser(@PathVariable String userId) {
        List<FavoriteDTO> favorites = favoriteService.getFavoritesForUser(userId);
        return ResponseEntity.ok(favorites);
    }
    
    /**
     * GET /api/admin/users/{userId}/favorites/{favoriteId}
     * Get a specific favorite for a user
     */
    @GetMapping("/users/{userId}/favorites/{favoriteId}")
    public ResponseEntity<FavoriteDTO> getFavoriteForUser(
            @PathVariable String userId,
            @PathVariable String favoriteId) {
        FavoriteDTO favorite = favoriteService.getFavoriteForUser(userId, favoriteId);
        return ResponseEntity.ok(favorite);
    }
    
    /**
     * PUT /api/admin/users/{userId}/favorites/{favoriteId}
     * Update a favorite for a user (alias, position, or default)
     */
    @PutMapping("/users/{userId}/favorites/{favoriteId}")
    public ResponseEntity<FavoriteDTO> updateFavoriteForUser(
            @PathVariable String userId,
            @PathVariable String favoriteId,
            @Valid @RequestBody FavoriteDTO dto) {
        FavoriteDTO updated = favoriteService.updateFavoriteForUser(userId, favoriteId, dto);
        return ResponseEntity.ok(updated);
    }
    
    /**
     * DELETE /api/admin/users/{userId}/favorites/{favoriteId}
     * Delete a favorite for a user
     * Returns 204
     */
    @DeleteMapping("/users/{userId}/favorites/{favoriteId}")
    public ResponseEntity<Void> deleteFavoriteForUser(
            @PathVariable String userId,
            @PathVariable String favoriteId) {
        favoriteService.deleteFavoriteForUser(userId, favoriteId);
        return ResponseEntity.noContent().build();
    }
    
    // ===================== PREFERENCES ADMIN ENDPOINTS =====================
    
    /**
     * GET /api/admin/users/{userId}/preferences
     * Get preferences for a user
     */
    @GetMapping("/users/{userId}/preferences")
    public ResponseEntity<UserPreferencesDTO> getPreferencesForUser(@PathVariable String userId) {
        UserPreferencesDTO preferences = userPreferencesService.getPreferencesForUser(userId);
        return ResponseEntity.ok(preferences);
    }
    
    /**
     * PUT /api/admin/users/{userId}/preferences
     * Update preferences for a user
     * Returns 200
     */
    @PutMapping("/users/{userId}/preferences")
    public ResponseEntity<UserPreferencesDTO> updatePreferencesForUser(
            @PathVariable String userId,
            @Valid @RequestBody UserPreferencesDTO dto) {
        UserPreferencesDTO updated = userPreferencesService.updatePreferencesForUser(userId, dto);
        return ResponseEntity.ok(updated);
    }
    
    /**
     * DELETE /api/admin/users/{userId}/preferences
     * Reset preferences for a user
     * Returns 200
     */
    @DeleteMapping("/users/{userId}/preferences")
    public ResponseEntity<Void> resetPreferencesForUser(@PathVariable String userId) {
        userPreferencesService.resetPreferencesForUser(userId);
        return ResponseEntity.ok().build();
    }
}
