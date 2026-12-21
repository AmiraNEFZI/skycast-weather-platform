package tn.esprit.irrigation.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import tn.esprit.irrigation.entity.RestrictionIrrigation;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface RestrictionIrrigationRepository extends JpaRepository<RestrictionIrrigation, Long> {
    
    List<RestrictionIrrigation> findByVilleId(String villeId);
    
    @Query("SELECT r FROM RestrictionIrrigation r WHERE r.villeId = :villeId AND :date BETWEEN r.dateDebut AND r.dateFin ORDER BY r.dateFin DESC")
    List<RestrictionIrrigation> findActivesAt(String villeId, LocalDate date);
    
    @Query("SELECT r FROM RestrictionIrrigation r WHERE r.villeId = :villeId " +
           "AND r.dateFin >= :today")
    List<RestrictionIrrigation> findActiveRestrictionsByVilleId(String villeId, LocalDate today);
    
    // Vérification doublon (insensible à la casse)
    @Query("SELECT CASE WHEN COUNT(r) > 0 THEN true ELSE false END FROM RestrictionIrrigation r " +
           "WHERE LOWER(TRIM(r.villeId)) = LOWER(TRIM(:villeId)) " +
           "AND r.dateDebut = :dateDebut AND r.dateFin = :dateFin")
    boolean existsByVilleIdIgnoreCaseAndDateDebutAndDateFin(String villeId, LocalDate dateDebut, LocalDate dateFin);
    
    // Vérification doublon excluant une restriction spécifique (pour modification)
    @Query("SELECT CASE WHEN COUNT(r) > 0 THEN true ELSE false END FROM RestrictionIrrigation r " +
           "WHERE LOWER(TRIM(r.villeId)) = LOWER(TRIM(:villeId)) " +
           "AND r.dateDebut = :dateDebut AND r.dateFin = :dateFin AND r.id <> :id")
    boolean existsByVilleIdIgnoreCaseAndDateDebutAndDateFinAndIdNot(String villeId, LocalDate dateDebut, LocalDate dateFin, Long id);
}
