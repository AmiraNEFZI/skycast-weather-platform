package tn.esprit.weatherhistory.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;
import tn.esprit.weatherhistory.entity.ImportLog;
import tn.esprit.weatherhistory.entity.ImportLog.StatutImport;

import java.util.List;

@Repository
public interface ImportLogRepository
        extends JpaRepository<ImportLog, Long>, JpaSpecificationExecutor<ImportLog> {

    /**
     * Historique des imports pour une ville
     */
    List<ImportLog> findByVilleIdOrderByCreatedAtDesc(String villeId);

    /**
     * Imports par statut
     */
    List<ImportLog> findByStatutOrderByCreatedAtDesc(StatutImport statut);

    /**
     * Derniers imports (audit)
     */
    List<ImportLog> findTop10ByOrderByCreatedAtDesc();
}
