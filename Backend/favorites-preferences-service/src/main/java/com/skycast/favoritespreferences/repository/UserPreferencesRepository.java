package com.skycast.favoritespreferences.repository;

import com.skycast.favoritespreferences.entity.UserPreferences;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserPreferencesRepository extends MongoRepository<UserPreferences, String> {
    
    /**
     * Find preferences by userId
     * Note: userId is the _id in MongoDB, so this method is optional
     */
    Optional<UserPreferences> findByUserId(String userId);
    
    /**
     * Find every user whose default city is this one (city deleted in MS1)
     */
    List<UserPreferences> findByDefaultCityId(Long defaultCityId);
}
