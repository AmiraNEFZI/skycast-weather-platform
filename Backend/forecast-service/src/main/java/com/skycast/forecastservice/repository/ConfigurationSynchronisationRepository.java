package com.skycast.forecastservice.repository;

import com.skycast.forecastservice.document.ConfigurationSynchronisation;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ConfigurationSynchronisationRepository extends MongoRepository<ConfigurationSynchronisation, String> {

    Optional<ConfigurationSynchronisation> findByVilleId(String villeId);

    boolean existsByVilleId(String villeId);

    /** Toutes les configurations actives (pour le scheduler) */
    List<ConfigurationSynchronisation> findByActiveTrue();

    void deleteByVilleId(String villeId);
    
    // Admin statistics
    long countByActive(Boolean active);
}
