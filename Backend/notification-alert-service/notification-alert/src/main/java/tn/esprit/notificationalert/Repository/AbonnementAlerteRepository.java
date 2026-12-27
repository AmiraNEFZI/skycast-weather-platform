package tn.esprit.notificationalert.Repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import tn.esprit.notificationalert.Entity.AbonnementAlerte;
import tn.esprit.notificationalert.Entity.CanalNotification;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AbonnementAlerteRepository
        extends JpaRepository<AbonnementAlerte, UUID> {

    @Query("""
            select a from AbonnementAlerte a
            join fetch a.regle r
            where r.createurId = :createurId
            order by r.id, a.canal
            """)
    List<AbonnementAlerte> listerParCreateur(
            @Param("createurId") String createurId);

    boolean existsByRegle_IdAndCanal(UUID regleId, CanalNotification canal);

    Optional<AbonnementAlerte> findByRegle_IdAndCanal(
            UUID regleId,
            CanalNotification canal);

    Optional<AbonnementAlerte> findByIdAndRegle_CreateurId(
            UUID id,
            String createurId);
}
