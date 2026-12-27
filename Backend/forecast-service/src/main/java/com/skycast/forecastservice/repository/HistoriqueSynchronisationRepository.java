package com.skycast.forecastservice.repository;

import com.skycast.forecastservice.document.HistoriqueSynchronisation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface HistoriqueSynchronisationRepository extends MongoRepository<HistoriqueSynchronisation, String> {
    
    Page<HistoriqueSynchronisation> findByVilleId(String villeId, Pageable pageable);
    
    Page<HistoriqueSynchronisation> findBySucces(Boolean succes, Pageable pageable);
    
    Page<HistoriqueSynchronisation> findByDateDebutBetween(LocalDateTime start, LocalDateTime end, Pageable pageable);
    
    List<HistoriqueSynchronisation> findTop10ByOrderByDateDebutDesc();
    
    List<HistoriqueSynchronisation> findBySuccesFalseOrderByDateDebutDesc();
    
    HistoriqueSynchronisation findFirstByVilleIdOrderByDateDebutDesc(String villeId);
    
    long countBySuccesAndDateDebutBetween(Boolean succes, LocalDateTime start, LocalDateTime end);
    
    long countBySucces(Boolean succes);
    
    long countByDateDebutBetween(LocalDateTime start, LocalDateTime end);
}
