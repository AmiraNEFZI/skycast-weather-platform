package com.skycast.favoritespreferences.service;

import com.skycast.favoritespreferences.dto.CityDto;
import com.skycast.favoritespreferences.dto.FavoriteDTO;
import com.skycast.favoritespreferences.entity.Favorite;
import com.skycast.favoritespreferences.event.FavoriteAddedEvent;
import com.skycast.favoritespreferences.exception.FavoriteAlreadyExistsException;
import com.skycast.favoritespreferences.exception.FavoriteLimitExceededException;
import com.skycast.favoritespreferences.exception.FavoriteNotFoundException;
import com.skycast.favoritespreferences.producer.FavoriteProducer;
import com.skycast.favoritespreferences.repository.FavoriteRepository;
import com.skycast.favoritespreferences.security.JwtUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class FavoriteService {
    
    private static final int MAX_FAVORITES = 20;
    
    private final FavoriteRepository favoriteRepository;
    private final JwtUtil jwtUtil;
    private final LocationService locationService;
    private final FavoriteProducer favoriteProducer;

    @Value("${ms1.location-service.validation-enabled:true}")
    private boolean validateCityWithMs1;
    
    /**
     * Get all favorites for current user, ordered by position
     */
    public List<FavoriteDTO> getUserFavorites() {
        String userId = jwtUtil.getUserIdFromToken();
        List<Favorite> favorites = favoriteRepository.findByUserIdOrderByPositionAsc(userId);
        return favorites.stream().map(this::toDTO).collect(Collectors.toList());
    }
    
    /**
     * Get a specific favorite by ID (security check: must belong to current user)
     */
    public FavoriteDTO getFavoriteById(String id) {
        String userId = jwtUtil.getUserIdFromToken();
        Favorite favorite = favoriteRepository.findByIdAndUserId(id, userId)
            .orElseThrow(() -> new FavoriteNotFoundException("Favorite not found with id: " + id));
        return toDTO(favorite);
    }
    
    /**
     * Add a new favorite
     * - Check if (userId, cityId) already exists → 409
     * - Validate cityId with MS1
     * - Check max 20 favorites → 409
     * - If first favorite → isDefault = true
     * - Otherwise → position = max + 1
     */
    public FavoriteDTO addFavorite(FavoriteDTO dto) {
        String userId = jwtUtil.getUserIdFromToken();
        
        // Check if favorite already exists
        if (favoriteRepository.countByUserIdAndCityId(userId, dto.getCityId()) > 0) {
            throw new FavoriteAlreadyExistsException(
                "Favorite already exists for this city (userId: " + userId + ", cityId: " + dto.getCityId() + ")");
        }
        
        // Appel synchrone a MS1 : la ville doit exister (sinon 404)
        CityDto city = resolveCity(dto);
        
        // Check max favorites limit
        long count = favoriteRepository.countByUserId(userId);
        if (count >= MAX_FAVORITES) {
            throw new FavoriteLimitExceededException(
                "Maximum " + MAX_FAVORITES + " favorites allowed per user");
        }
        
        // Determine position and isDefault
        int maxPosition = getMaxPosition(userId);
        int position = (count == 0) ? 1 : maxPosition + 1;
        boolean isDefault = (count == 0);
        
        // Build and save favorite
        Favorite favorite = Favorite.builder()
            .userId(userId)
            .cityId(dto.getCityId())
            .cityName(city.name())
            .country(city.countryCode())
            .alias(dto.getAlias())
            .position(position)
            .isDefault(isDefault)
            .build();
        
        favorite.prePersist();
        Favorite saved = favoriteRepository.save(favorite);

        // PRODUCER : publication asynchrone de l'evenement "favorite.added".
        // MS4 n'attend pas MS5 : la reponse HTTP est renvoyee tout de suite.
        favoriteProducer.publishFavoriteAdded(FavoriteAddedEvent.builder()
            .favoriteId(saved.getId())
            .userId(userId)
            .cityId(saved.getCityId())
            .cityName(saved.getCityName())
            .country(saved.getCountry())
            .occurredAt(Instant.now())
            .build());

        return toDTO(saved);
    }
    
    /**
     * Demande la ville a MS1 : le nom et le pays enregistres sont ceux de MS1.
     * Si la verification est desactivee, garde le nom et le pays envoyes par le client.
     */
    private CityDto resolveCity(FavoriteDTO dto) {
        if (!validateCityWithMs1) {
            return new CityDto(dto.getCityId(), dto.getCityName(), null, null, null, dto.getCountry(), null);
        }
        return locationService.getCity(dto.getCityId());
    }
    
    /**
     * Update a favorite (alias and/or position)
     * - Cannot modify cityId or isDefault directly (use dedicated endpoint for isDefault)
     */
    public FavoriteDTO updateFavorite(String id, FavoriteDTO dto) {
        String userId = jwtUtil.getUserIdFromToken();
        
        Favorite favorite = favoriteRepository.findByIdAndUserId(id, userId)
            .orElseThrow(() -> new FavoriteNotFoundException("Favorite not found with id: " + id));
        
        if (dto.getAlias() != null) {
            favorite.setAlias(dto.getAlias());
        }
        
        if (dto.getPosition() != null && !dto.getPosition().equals(favorite.getPosition())) {
            reorderFavorites(userId, favorite.getPosition(), dto.getPosition());
            favorite.setPosition(dto.getPosition());
        }
        
        Favorite updated = favoriteRepository.save(favorite);
        return toDTO(updated);
    }
    
    /**
     * Set a favorite as default
     * - Remove isDefault from current default
     * - Set isDefault = true on specified favorite
     */
    public FavoriteDTO setDefaultFavorite(String id) {
        String userId = jwtUtil.getUserIdFromToken();
        
        Favorite favorite = favoriteRepository.findByIdAndUserId(id, userId)
            .orElseThrow(() -> new FavoriteNotFoundException("Favorite not found with id: " + id));
        
        // Remove default from previous default
        favoriteRepository.findByUserIdAndIsDefaultTrue(userId).ifPresent(currentDefault -> {
            if (!currentDefault.getId().equals(id)) {
                currentDefault.setIsDefault(false);
                favoriteRepository.save(currentDefault);
            }
        });
        
        // Set as default
        favorite.setIsDefault(true);
        Favorite updated = favoriteRepository.save(favorite);
        return toDTO(updated);
    }
    
    /**
     * Delete a favorite
     * - If deleted favorite was default → set next one as default
     * - Reorder remaining favorites
     */
    public void deleteFavorite(String id) {
        String userId = jwtUtil.getUserIdFromToken();
        
        Favorite favorite = favoriteRepository.findByIdAndUserId(id, userId)
            .orElseThrow(() -> new FavoriteNotFoundException("Favorite not found with id: " + id));
        
        deleteAndReorder(favorite);
    }
    
    /**
     * City deleted in MS1 : remove it from the favorites of every user.
     * No JWT here : called by the RabbitMQ consumer. Returns the number of removed favorites.
     */
    public int removeFavoritesOfDeletedCity(Long cityId) {
        List<Favorite> favorites = favoriteRepository.findByCityId(cityId);
        favorites.forEach(this::deleteAndReorder);
        return favorites.size();
    }
    
    private void deleteAndReorder(Favorite favorite) {
        String userId = favorite.getUserId();
        boolean wasDefault = Boolean.TRUE.equals(favorite.getIsDefault());
        
        favoriteRepository.deleteById(favorite.getId());
        
        // Reorder remaining favorites
        List<Favorite> remaining = favoriteRepository.findByUserIdOrderByPositionAsc(userId);
        int newPosition = 1;
        for (Favorite f : remaining) {
            f.setPosition(newPosition++);
            favoriteRepository.save(f);
        }
        
        // If deleted was default, set first remaining as default
        if (wasDefault && !remaining.isEmpty()) {
            Favorite firstRemaining = remaining.get(0);
            firstRemaining.setIsDefault(true);
            favoriteRepository.save(firstRemaining);
        }
    }
    
    /**
     * Admin: Get all favorites with optional filters
     */
    public List<FavoriteDTO> getAllFavorites(String userId, Long cityId) {
        List<Favorite> favorites = favoriteRepository.findAllWithFilters(userId, cityId);
        return favorites.stream().map(this::toDTO).collect(Collectors.toList());
    }
    
    /**
     * Admin: Create a favorite for another user
     */
    public FavoriteDTO createFavoriteForUser(String userId, FavoriteDTO dto) {
        // Check if favorite already exists
        if (favoriteRepository.countByUserIdAndCityId(userId, dto.getCityId()) > 0) {
            throw new FavoriteAlreadyExistsException(
                "Favorite already exists for this city (userId: " + userId + ", cityId: " + dto.getCityId() + ")");
        }
        
        // Appel synchrone a MS1 : la ville doit exister (sinon 404)
        CityDto city = resolveCity(dto);
        
        // Check max favorites limit
        long count = favoriteRepository.countByUserId(userId);
        if (count >= MAX_FAVORITES) {
            throw new FavoriteLimitExceededException(
                "Maximum " + MAX_FAVORITES + " favorites allowed per user");
        }
        
        int maxPosition = getMaxPosition(userId);
        int position = (count == 0) ? 1 : maxPosition + 1;
        boolean isDefault = (count == 0);
        
        Favorite favorite = Favorite.builder()
            .userId(userId)
            .cityId(dto.getCityId())
            .cityName(city.name())
            .country(city.countryCode())
            .alias(dto.getAlias())
            .position(position)
            .isDefault(isDefault)
            .build();
        
        favorite.prePersist();
        Favorite saved = favoriteRepository.save(favorite);
        return toDTO(saved);
    }
    
    /**
     * Admin: Get favorites for a specific user
     */
    public List<FavoriteDTO> getFavoritesForUser(String userId) {
        List<Favorite> favorites = favoriteRepository.findByUserIdOrderByPositionAsc(userId);
        return favorites.stream().map(this::toDTO).collect(Collectors.toList());
    }
    
    /**
     * Admin: Get a specific favorite for a user
     */
    public FavoriteDTO getFavoriteForUser(String userId, String id) {
        Favorite favorite = favoriteRepository.findByIdAndUserId(id, userId)
            .orElseThrow(() -> new FavoriteNotFoundException("Favorite not found with id: " + id));
        return toDTO(favorite);
    }
    
    /**
     * Admin: Update a favorite for another user
     */
    public FavoriteDTO updateFavoriteForUser(String userId, String id, FavoriteDTO dto) {
        Favorite favorite = favoriteRepository.findByIdAndUserId(id, userId)
            .orElseThrow(() -> new FavoriteNotFoundException("Favorite not found with id: " + id));
        
        if (dto.getAlias() != null) {
            favorite.setAlias(dto.getAlias());
        }
        
        if (dto.getPosition() != null && !dto.getPosition().equals(favorite.getPosition())) {
            reorderFavorites(userId, favorite.getPosition(), dto.getPosition());
            favorite.setPosition(dto.getPosition());
        }
        
        Favorite updated = favoriteRepository.save(favorite);
        return toDTO(updated);
    }
    
    /**
     * Admin: Delete a favorite for another user
     */
    public void deleteFavoriteForUser(String userId, String id) {
        Favorite favorite = favoriteRepository.findByIdAndUserId(id, userId)
            .orElseThrow(() -> new FavoriteNotFoundException("Favorite not found with id: " + id));
        
        boolean wasDefault = favorite.getIsDefault();
        
        favoriteRepository.deleteById(id);
        
        List<Favorite> remaining = favoriteRepository.findByUserIdOrderByPositionAsc(userId);
        int newPosition = 1;
        for (Favorite f : remaining) {
            f.setPosition(newPosition++);
            favoriteRepository.save(f);
        }
        
        if (wasDefault && !remaining.isEmpty()) {
            Favorite firstRemaining = remaining.get(0);
            firstRemaining.setIsDefault(true);
            favoriteRepository.save(firstRemaining);
        }
    }
    
    /**
     * Helper: Get max position for a user
     */
    private int getMaxPosition(String userId) {
        List<Favorite> favorites = favoriteRepository.findByUserIdOrderByPositionAsc(userId);
        if (favorites.isEmpty()) {
            return 0;
        }
        return favorites.stream().mapToInt(Favorite::getPosition).max().orElse(0);
    }
    
    /**
     * Helper: Reorder favorites when position changes
     */
    private void reorderFavorites(String userId, int oldPosition, int newPosition) {
        List<Favorite> favorites = favoriteRepository.findByUserIdOrderByPositionAsc(userId);
        
        if (newPosition < 1 || newPosition > favorites.size()) {
            throw new IllegalArgumentException("Invalid position: " + newPosition);
        }
        
        for (Favorite f : favorites) {
            if (f.getPosition() == oldPosition) {
                // Skip the one being moved
                continue;
            }
            
            if (oldPosition < newPosition) {
                // Moving forward
                if (f.getPosition() > oldPosition && f.getPosition() <= newPosition) {
                    f.setPosition(f.getPosition() - 1);
                    favoriteRepository.save(f);
                }
            } else {
                // Moving backward
                if (f.getPosition() >= newPosition && f.getPosition() < oldPosition) {
                    f.setPosition(f.getPosition() + 1);
                    favoriteRepository.save(f);
                }
            }
        }
    }
    
    private FavoriteDTO toDTO(Favorite favorite) {
        return FavoriteDTO.builder()
            .id(favorite.getId())
            .userId(favorite.getUserId())
            .cityId(favorite.getCityId())
            .cityName(favorite.getCityName())
            .country(favorite.getCountry())
            .alias(favorite.getAlias())
            .position(favorite.getPosition())
            .isDefault(favorite.getIsDefault())
            .createdAt(favorite.getCreatedAt())
            .alertsEnabled(favorite.getAlertsEnabled())
            .alertId(favorite.getAlertId())
            .build();
    }
}
