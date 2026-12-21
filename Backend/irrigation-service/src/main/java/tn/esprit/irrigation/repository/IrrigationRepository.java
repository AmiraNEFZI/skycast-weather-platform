package tn.esprit.irrigation.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.irrigation.entity.Irrigation;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface IrrigationRepository extends JpaRepository<Irrigation, Long> {
    
    List<Irrigation> findByParcelleId(Long parcelleId);
    
    List<Irrigation> findByParcelleIdOrderByDateIrrigationDesc(Long parcelleId);
    
    Optional<Irrigation> findByIdAndParcelleId(Long id, Long parcelleId);
    
    List<Irrigation> findByParcelleIdAndDateIrrigation(Long parcelleId, LocalDate dateIrrigation);
    
    List<Irrigation> findByParcelleIdAndDateIrrigationGreaterThan(Long parcelleId, LocalDate date);
    
    List<Irrigation> findByParcelleIdAndDateIrrigationGreaterThanEqual(Long parcelleId, LocalDate date);
    
    @Query("SELECT SUM(i.quantiteMm) FROM Irrigation i WHERE i.parcelle.id = :parcelleId AND i.dateIrrigation = :date")
    Double sumQuantiteMmByParcelleIdAndDate(Long parcelleId, LocalDate date);
    
    @Query("SELECT SUM(i.quantiteMm) FROM Irrigation i WHERE i.parcelle.id = :parcelleId " +
           "AND i.dateIrrigation >= :dateSemis")
    Double sumQuantiteMmByParcelleIdSinceDate(Long parcelleId, LocalDate dateSemis);
    
    @Query("SELECT SUM(i.volumeM3) FROM Irrigation i WHERE i.parcelle.id = :parcelleId " +
           "AND i.dateIrrigation >= :dateSemis")
    Double sumVolumeM3ByParcelleIdSinceDate(Long parcelleId, LocalDate dateSemis);
    
    @Modifying
    @Transactional
    void deleteByParcelleId(Long parcelleId);
}
