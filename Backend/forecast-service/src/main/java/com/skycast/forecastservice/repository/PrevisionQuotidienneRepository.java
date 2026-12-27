package com.skycast.forecastservice.repository;

import com.skycast.forecastservice.document.PrevisionQuotidienne;
import com.skycast.forecastservice.enums.SourcePrevision;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface PrevisionQuotidienneRepository extends MongoRepository<PrevisionQuotidienne, String> {

    List<PrevisionQuotidienne> findByVilleIdOrderByDateAsc(String villeId);

    Optional<PrevisionQuotidienne> findByVilleIdAndDate(String villeId, LocalDate date);

    boolean existsByVilleIdAndDate(String villeId, LocalDate date);

    List<PrevisionQuotidienne> findByVilleIdAndSource(String villeId, SourcePrevision source);

    /** Nettoyage des prévisions passées */
    List<PrevisionQuotidienne> findByDateBefore(LocalDate date);

    /** Purge d'une ville entière */
    void deleteByVilleId(String villeId);

    /** Suppression par ville et source (synchro partielle) */
    void deleteByVilleIdAndSource(String villeId, SourcePrevision source);
    
    // Admin statistics  
    long countByModifieLeBetween(java.time.LocalDateTime start, java.time.LocalDateTime end);
}
