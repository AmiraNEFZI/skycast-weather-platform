package tn.esprit.notificationalert.Entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;

@Entity
@Table(
        name = "alertes_publiques_ville",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_alerte_publique_ville_type",
                columnNames = {"city_id", "alert_type"}))
public class AlertePubliqueVille {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long alertId;

    @Column(name = "city_id", nullable = false)
    private Long cityId;

    @Column(name = "alert_type", nullable = false, length = 60)
    private String alertType;

    @Column(name = "condition_active", nullable = false)
    private boolean conditionActive;

    @Column(name = "published_active", nullable = false)
    private boolean publishedActive;

    @Column(name = "last_evaluated_at")
    private Instant lastEvaluatedAt;

    protected AlertePubliqueVille() {
    }

    public AlertePubliqueVille(Long cityId, String alertType) {
        this.cityId = cityId;
        this.alertType = alertType;
    }

    public Long getAlertId() {
        return alertId;
    }

    public Long getCityId() {
        return cityId;
    }

    public String getAlertType() {
        return alertType;
    }

    public boolean isConditionActive() {
        return conditionActive;
    }

    public void setConditionActive(boolean conditionActive) {
        this.conditionActive = conditionActive;
    }

    public boolean isPublishedActive() {
        return publishedActive;
    }

    public void markPublished(boolean active) {
        this.publishedActive = active;
    }

    public Instant getLastEvaluatedAt() {
        return lastEvaluatedAt;
    }

    public void setLastEvaluatedAt(Instant lastEvaluatedAt) {
        this.lastEvaluatedAt = lastEvaluatedAt;
    }
}
