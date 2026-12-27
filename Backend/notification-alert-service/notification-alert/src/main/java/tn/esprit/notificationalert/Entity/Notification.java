package tn.esprit.notificationalert.Entity;

import jakarta.persistence.*;
import tn.esprit.notificationalert.Entity.enums.TypeNotification;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
        name = "notifications",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_notification_utilisateur_type_reference",
                        columnNames = {
                                "utilisateur_id",
                                "type",
                                "reference_id"
                        }
                )
        }
)
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "utilisateur_id", nullable = false)
    private String utilisateurId;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false)
    private TypeNotification type;

    @Column(name = "message", nullable = false, length = 1000)
    private String message;

    @Column(
            name = "date_creation",
            nullable = false,
            updatable = false
    )
    private Instant dateCreation;

    @Column(name = "lue", nullable = false)
    private boolean lue = false;

    @Column(name = "reference_id", nullable = false)
    private String referenceId;

    protected Notification() {
        // Constructeur nécessaire à JPA.
    }

    public Notification(
            String utilisateurId,
            TypeNotification type,
            String message,
            String referenceId) {

        this.utilisateurId = utilisateurId;
        this.type = type;
        this.message = message;
        this.referenceId = referenceId;
    }

    @PrePersist
    private void initialiserDateCreation() {
        this.dateCreation = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public String getUtilisateurId() {
        return utilisateurId;
    }

    public TypeNotification getType() {
        return type;
    }

    public String getMessage() {
        return message;
    }

    public Instant getDateCreation() {
        return dateCreation;
    }

    public boolean isLue() {
        return lue;
    }

    public String getReferenceId() {
        return referenceId;
    }

    public void marquerCommeLue() {
        this.lue = true;
    }
}