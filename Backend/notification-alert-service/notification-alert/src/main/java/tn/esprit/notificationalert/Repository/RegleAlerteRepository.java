package tn.esprit.notificationalert.Repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import tn.esprit.notificationalert.Entity.RegleAlerte;
import tn.esprit.notificationalert.Entity.enums.TypeMesure;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RegleAlerteRepository
        extends JpaRepository<RegleAlerte, UUID> {

    List<RegleAlerte> findAllByCreateurId(String createurId);

    List<RegleAlerte> findAllByLocalisationId(Long localisationId);

    Optional<RegleAlerte> findByIdAndCreateurId(
            UUID id,
            String createurId);

    List<RegleAlerte> findAllByLocalisationIdAndActiveTrueAndMesureIn(
            Long localisationId,
            Collection<TypeMesure> mesures);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from RegleAlerte r where r.id = :id")
    Optional<RegleAlerte> verrouillerParId(
            @Param("id") UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select r from RegleAlerte r
            where r.id = :id
              and r.createurId = :createurId
            """)
    Optional<RegleAlerte> verrouillerParIdEtCreateur(
            @Param("id") UUID id,
            @Param("createurId") String createurId);
}