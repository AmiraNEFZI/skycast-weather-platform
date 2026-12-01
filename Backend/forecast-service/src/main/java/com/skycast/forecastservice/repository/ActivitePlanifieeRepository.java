package com.skycast.forecastservice.repository;

import com.skycast.forecastservice.document.ActivitePlanifiee;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface ActivitePlanifieeRepository extends MongoRepository<ActivitePlanifiee, String> {

    List<ActivitePlanifiee> findByAuteurIdOrderByDateActiviteAsc(String auteurId);

    /** Activités à venir d'un utilisateur (pour vérifier la limite de 10) */
    List<ActivitePlanifiee> findByAuteurIdAndDateActiviteGreaterThanEqual(String auteurId, LocalDate today);

    /** Toutes les activités à venir d'une ville (recalcul des verdicts après synchro) */
    List<ActivitePlanifiee> findByVilleIdAndDateActiviteGreaterThanEqual(String villeId, LocalDate today);

    /** Nettoyage : activités terminées depuis plus de 30 jours */
    List<ActivitePlanifiee> findByModifieLeBefore(LocalDateTime threshold);

    /** Purge d'une ville (LocationDeleted) */
    void deleteByVilleId(String villeId);

    /** Nettoyage par date d'activité passée */
    List<ActivitePlanifiee> findByDateActiviteBefore(LocalDate date);
}
