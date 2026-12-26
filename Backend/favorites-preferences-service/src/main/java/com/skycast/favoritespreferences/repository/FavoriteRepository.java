package com.skycast.favoritespreferences.repository;

import com.skycast.favoritespreferences.entity.Favorite;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FavoriteRepository extends MongoRepository<Favorite, String> {
    
    /**
     * Find all favorites for a user, ordered by position
     */
    List<Favorite> findByUserIdOrderByPositionAsc(String userId);
    
    /**
     * Find a specific favorite by id and userId (security check)
     */
    Optional<Favorite> findByIdAndUserId(String id, String userId);
    
    /**
     * Check if a favorite exists (userId, cityId)
     */
    long countByUserIdAndCityId(String userId, Long cityId);
    
    /**
     * Count total favorites for a user
     */
    long countByUserId(String userId);
    
    /**
     * Find all favorites for admin (with optional filters)
     */
    @Query("{ 'userId': ?#{ [0] == null ? { $exists: true } : [0] }, 'cityId': ?#{ [1] == null ? { $exists: true } : [1] } }")
    List<Favorite> findAllWithFilters(String userId, Long cityId);
    
    /**
     * Find default favorite for a user
     */
    Optional<Favorite> findByUserIdAndIsDefaultTrue(String userId);
    
    /**
     * Find by userId and cityId (for checking uniqueness)
     */
    Optional<Favorite> findByUserIdAndCityId(String userId, Long cityId);
    
    /**
     * Find the favorites of every user for a city (city deleted in MS1)
     */
    List<Favorite> findByCityId(Long cityId);
    
    /**
     * Get max position for a user
     */
    @Query("{ 'userId': ?0 }")
    List<Favorite> findMaxPositionByUserId(String userId);
}
