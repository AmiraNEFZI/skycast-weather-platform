package tn.esprit.irrigation.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.irrigation.entity.BilanHydrique;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface BilanHydriqueRepository extends JpaRepository<BilanHydrique, Long> {
    
    Optional<BilanHydrique> findByParcelleIdAndDateBilan(Long parcelleId, LocalDate dateBilan);
    
    Optional<BilanHydrique> findFirstByParcelleIdOrderByDateBilanDesc(Long parcelleId);
    
    Page<BilanHydrique> findByParcelleIdAndDateBilanBetweenOrderByDateBilanDesc(
            Long parcelleId, LocalDate from, LocalDate to, Pageable pageable);
    
    List<BilanHydrique> findByParcelleIdAndDateBilanGreaterThanEqual(Long parcelleId, LocalDate dateSemis);
    
    @Query("SELECT b FROM BilanHydrique b WHERE b.parcelle.id = :parcelleId " +
           "AND b.dateBilan = (SELECT MAX(b2.dateBilan) FROM BilanHydrique b2 WHERE b2.parcelle.id = :parcelleId)")
    Optional<BilanHydrique> findLastBilanByParcelleId(Long parcelleId);
    
    @Modifying
    @Transactional
    long deleteByDateBilanBefore(LocalDate date);
    
    @Modifying
    @Transactional
    long deleteByParcelleIdAndDateBilanGreaterThanEqual(Long parcelleId, LocalDate dateDebut);
    
    @Modifying
    @Transactional
    void deleteByParcelleId(Long parcelleId);
}
