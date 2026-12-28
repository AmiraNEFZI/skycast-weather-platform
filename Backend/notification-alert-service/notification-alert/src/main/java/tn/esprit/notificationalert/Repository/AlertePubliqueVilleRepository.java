package tn.esprit.notificationalert.Repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import tn.esprit.notificationalert.Entity.AlertePubliqueVille;

import java.util.List;
import java.util.Optional;

public interface AlertePubliqueVilleRepository
        extends JpaRepository<AlertePubliqueVille, Long> {

    List<AlertePubliqueVille> findAllByCityId(Long cityId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select a from AlertePubliqueVille a
            where a.cityId = :cityId and a.alertType = :alertType
            """)
    Optional<AlertePubliqueVille> verrouillerParVilleEtType(
            @Param("cityId") Long cityId,
            @Param("alertType") String alertType);
}
