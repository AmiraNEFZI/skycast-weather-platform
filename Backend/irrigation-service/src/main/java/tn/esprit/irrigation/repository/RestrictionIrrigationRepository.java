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
    
    @Query("SELECT r FROM RestrictionIrrigation r WHERE r.villeId = :villeId " +
           "AND :date BETWEEN r.dateDebut AND r.dateFin")
    Optional<RestrictionIrrigation> findActiveRestrictionByVilleIdAndDate(String villeId, LocalDate date);
    
    @Query("SELECT r FROM RestrictionIrrigation r WHERE r.villeId = :villeId " +
           "AND r.dateFin >= :today")
    List<RestrictionIrrigation> findActiveRestrictionsByVilleId(String villeId, LocalDate today);
}
