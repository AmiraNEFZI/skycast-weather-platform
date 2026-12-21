package tn.esprit.irrigation.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import tn.esprit.irrigation.entity.Parcelle;
import tn.esprit.irrigation.enums.StatutParcelle;

import java.util.List;
import java.util.Optional;

@Repository
public interface ParcelleRepository extends JpaRepository<Parcelle, Long> {
    List<Parcelle> findByUserId(String userId);
    
    List<Parcelle> findByUserIdAndStatut(String userId, StatutParcelle statut);
    
    Optional<Parcelle> findByIdAndUserId(Long id, String userId);
    
    boolean existsByCultureId(Long cultureId);
    
    long countByCultureId(Long cultureId);
    
    List<Parcelle> findByStatut(StatutParcelle statut);
    
    long countByStatut(StatutParcelle statut);
    
    @Query("SELECT DISTINCT p.villeId FROM Parcelle p WHERE p.statut = :statut")
    List<String> findDistinctVilleIdsByStatut(StatutParcelle statut);
    
    @Query("SELECT COUNT(DISTINCT p.villeId) FROM Parcelle p WHERE p.statut = :statut")
    long countDistinctVillesByStatut(StatutParcelle statut);
    
    List<Parcelle> findByVilleIdAndStatut(String villeId, StatutParcelle statut);
    
    // Méthodes pour admin : tous utilisateurs
    List<Parcelle> findByVilleId(String villeId);
    
    List<Parcelle> findAllByOrderByIdDesc();
}
