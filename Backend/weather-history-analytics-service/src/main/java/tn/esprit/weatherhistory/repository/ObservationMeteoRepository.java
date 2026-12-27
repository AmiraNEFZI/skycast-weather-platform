package tn.esprit.weatherhistory.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import tn.esprit.weatherhistory.entity.ObservationMeteo;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface ObservationMeteoRepository extends JpaRepository<ObservationMeteo, Long> {

    /**
     * Recherche paginée avec filtres optionnels
     */
    @Query("SELECT o FROM ObservationMeteo o WHERE " +
           "(:villeId IS NULL OR o.villeId = :villeId) AND " +
           "(:from IS NULL OR o.dateObservation >= :from) AND " +
           "(:to IS NULL OR o.dateObservation <= :to)")
    Page<ObservationMeteo> findAllFiltered(
            @Param("villeId") String villeId,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to,
            Pageable pageable);

    /**
     * Vérifier l'existence d'une observation (ville + date)
     */
    boolean existsByVilleIdAndDateObservation(String villeId, LocalDate dateObservation);

    /**
     * Trouver une observation par ville et date
     */
    Optional<ObservationMeteo> findByVilleIdAndDateObservation(String villeId, LocalDate dateObservation);

    /**
     * Liste des observations d'une ville sur une période (pour séries temporelles)
     */
    List<ObservationMeteo> findByVilleIdAndDateObservationBetweenOrderByDateObservationAsc(
            String villeId, LocalDate from, LocalDate to);

    /**
     * Supprimer toutes les observations d'une ville (lors de location.deleted)
     */
    @Modifying
    @Query("DELETE FROM ObservationMeteo o WHERE o.villeId = :villeId")
    int deleteByVilleId(@Param("villeId") String villeId);

    /**
     * Compter les observations d'une ville sur une période
     */
    long countByVilleIdAndDateObservationBetween(String villeId, LocalDate from, LocalDate to);

    /**
     * Statistiques agrégées pour une ville et période (natives pour performance)
     */
    @Query(value = "SELECT " +
           "MIN(temp_min) as min_temp, " +
           "MAX(temp_max) as max_temp, " +
           "AVG(temp_moy) as avg_temp, " +
           "STDDEV(temp_moy) as stddev_temp, " +
           "SUM(precipitation_mm) as total_pluie, " +
           "COUNT(CASE WHEN precipitation_mm > 0 THEN 1 END) as nb_jours_pluie, " +
           "MAX(vent_max_kmh) as vent_max " +
           "FROM observation_meteo " +
           "WHERE ville_id = :villeId " +
           "AND date_observation BETWEEN :from AND :to",
           nativeQuery = true)
    Object[] getStatistiquesAggregees(
            @Param("villeId") String villeId,
            @Param("from") LocalDate from,
            @Param("to") LocalDate to);

    /**
     * Trouver le jour le plus chaud
     */
    Optional<ObservationMeteo> findFirstByVilleIdAndDateObservationBetweenOrderByTempMaxDesc(
            String villeId, LocalDate from, LocalDate to);

    /**
     * Trouver le jour le plus froid
     */
    Optional<ObservationMeteo> findFirstByVilleIdAndDateObservationBetweenOrderByTempMinAsc(
            String villeId, LocalDate from, LocalDate to);
}
