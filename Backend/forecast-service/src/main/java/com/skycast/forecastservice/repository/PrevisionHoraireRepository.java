package com.skycast.forecastservice.repository;

import com.skycast.forecastservice.document.PrevisionHoraire;
import com.skycast.forecastservice.enums.SourcePrevision;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface PrevisionHoraireRepository extends MongoRepository<PrevisionHoraire, String> {

    List<PrevisionHoraire> findByVilleIdOrderByDateHeureAsc(String villeId);

    Optional<PrevisionHoraire> findByVilleIdAndDateHeure(String villeId, LocalDateTime dateHeure);

    boolean existsByVilleIdAndDateHeure(String villeId, LocalDateTime dateHeure);

    /** Utilisé par la synchro pour ne remplacer que les prévisions OPEN_METEO */
    List<PrevisionHoraire> findByVilleIdAndSource(String villeId, SourcePrevision source);

    /** Nettoyage des prévisions passées */
    List<PrevisionHoraire> findByDateHeureBefore(LocalDateTime dateHeure);

    /** Purge d'une ville entière */
    void deleteByVilleId(String villeId);

    /** Suppression par ville et source (synchro partielle) */
    void deleteByVilleIdAndSource(String villeId, SourcePrevision source);
    
    // Admin statistics
    long countByModifieLeBetween(LocalDateTime start, LocalDateTime end);
}
