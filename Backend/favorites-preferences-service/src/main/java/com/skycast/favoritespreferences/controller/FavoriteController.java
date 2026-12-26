package com.skycast.favoritespreferences.controller;

import com.skycast.favoritespreferences.dto.CityDto;
import com.skycast.favoritespreferences.dto.FavoriteDTO;
import com.skycast.favoritespreferences.service.FavoriteService;
import com.skycast.favoritespreferences.service.LocationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

/**
 * User Favorites API
 * Routes: /api/users/me/favorites
 */
@RestController
@RequestMapping("/users/me/favorites")
@RequiredArgsConstructor
public class FavoriteController {
    
    private final FavoriteService favoriteService;
    private final LocationService locationService;
    
    /**
     * GET /api/users/me/favorites
     * List all favorites (sorted by position)
     */
    @GetMapping
    public ResponseEntity<List<FavoriteDTO>> getFavorites() {
        List<FavoriteDTO> favorites = favoriteService.getUserFavorites();
        return ResponseEntity.ok(favorites);
    }
    
    /**
     * POST /api/users/me/favorites
     * Add a new favorite
     * Returns 201 + Location header
     * Returns 409 if already exists or limit exceeded
     */
    @PostMapping
    public ResponseEntity<FavoriteDTO> addFavorite(@Valid @RequestBody FavoriteDTO dto) {
        FavoriteDTO created = favoriteService.addFavorite(dto);
        return ResponseEntity
            .created(URI.create("/api/users/me/favorites/" + created.getId()))
            .body(created);
    }
    
    /**
     * GET /api/users/me/favorites/{favoriteId}
     * Get a specific favorite
     */
    @GetMapping("/{favoriteId}")
    public ResponseEntity<FavoriteDTO> getFavoriteById(@PathVariable String favoriteId) {
        FavoriteDTO favorite = favoriteService.getFavoriteById(favoriteId);
        return ResponseEntity.ok(favorite);
    }
    
    /**
     * GET /api/users/me/favorites/city/{cityId}
     * Demonstration de l'appel synchrone MS4 -> MS1 (OpenFeign)
     * Returns 404 if the city does not exist, 503 if MS1 is down
     */
    @GetMapping("/city/{cityId}")
    public ResponseEntity<CityDto> getCityFromMs1(@PathVariable Long cityId) {
        return ResponseEntity.ok(locationService.getCity(cityId));
    }
    
    /**
     * PUT /api/users/me/favorites/{favoriteId}
     * Update favorite (alias and/or position)
     */
    @PutMapping("/{favoriteId}")
    public ResponseEntity<FavoriteDTO> updateFavorite(
            @PathVariable String favoriteId,
            @Valid @RequestBody FavoriteDTO dto) {
        FavoriteDTO updated = favoriteService.updateFavorite(favoriteId, dto);
        return ResponseEntity.ok(updated);
    }
    
    /**
     * DELETE /api/users/me/favorites/{favoriteId}
     * Delete a favorite
     * Returns 204 No Content
     */
    @DeleteMapping("/{favoriteId}")
    public ResponseEntity<Void> deleteFavorite(@PathVariable String favoriteId) {
        favoriteService.deleteFavorite(favoriteId);
        return ResponseEntity.noContent().build();
    }
    
    /**
     * PUT /api/users/me/favorites/{favoriteId}/default
     * Set a favorite as default (no body required)
     * Returns 200
     */
    @PutMapping("/{favoriteId}/default")
    public ResponseEntity<FavoriteDTO> setDefaultFavorite(@PathVariable String favoriteId) {
        FavoriteDTO updated = favoriteService.setDefaultFavorite(favoriteId);
        return ResponseEntity.ok(updated);
    }
}
