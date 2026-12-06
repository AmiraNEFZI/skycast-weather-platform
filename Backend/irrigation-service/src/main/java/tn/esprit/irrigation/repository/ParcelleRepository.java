package tn.esprit.irrigation.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import tn.esprit.irrigation.entity.Parcelle;
import tn.esprit.irrigation.enums.StatutParcelle;

import java.util.List;

@Repository
public interface ParcelleRepository extends JpaRepository<Parcelle, Long> {
    List<Parcelle> findByUserId(String userId);
    
    boolean existsByCultureId(Long cultureId);
    
    List<Parcelle> findByStatut(StatutParcelle statut);
    
    @Query("SELECT DISTINCT p.villeId FROM Parcelle p WHERE p.statut = :statut")
    List<String> findDistinctVilleIdsByStatut(StatutParcelle statut);
    
    List<Parcelle> findByVilleIdAndStatut(String villeId, StatutParcelle statut);
}
