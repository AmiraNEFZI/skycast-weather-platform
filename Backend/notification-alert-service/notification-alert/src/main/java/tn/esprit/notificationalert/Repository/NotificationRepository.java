package tn.esprit.notificationalert.Repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.notificationalert.Entity.Notification;
import tn.esprit.notificationalert.Entity.enums.TypeNotification;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface NotificationRepository
        extends JpaRepository<Notification, UUID> {

    List<Notification> findAllByUtilisateurIdOrderByDateCreationDesc(
            String utilisateurId);

    Optional<Notification> findByIdAndUtilisateurId(
            UUID id,
            String utilisateurId);

    long countByUtilisateurIdAndLueFalse(
            String utilisateurId);

    Optional<Notification> findByUtilisateurIdAndTypeAndReferenceId(
            String utilisateurId,
            TypeNotification type,
            String referenceId);
}