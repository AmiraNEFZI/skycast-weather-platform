package tn.esprit.notificationalert.Repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.notificationalert.Entity.RegleAlerte;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RegleAlerteRepository
        extends JpaRepository<RegleAlerte, UUID> {

    List<RegleAlerte> findAllByCreateurId(String createurId);

    Optional<RegleAlerte> findByIdAndCreateurId(
            UUID id, String createurId);
}