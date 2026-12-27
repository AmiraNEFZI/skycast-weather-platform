package tn.esprit.notificationalert.Entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import tn.esprit.notificationalert.Entity.enums.OperateurComparaison;
import tn.esprit.notificationalert.Entity.enums.TypeMesure;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Set;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "regles_alerte")
public class RegleAlerte {

    @OneToMany(mappedBy = "regle", cascade = CascadeType.REMOVE, orphanRemoval = true)
    private Set<AbonnementAlerte> abonnements = new HashSet<>();

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String createurId;

    @Column(nullable = false)
    private Long localisationId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TypeMesure mesure;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OperateurComparaison operateur;

    @Column(nullable = false, precision = 12, scale = 4)
    private BigDecimal seuil;

    @Column(nullable = false)
    private String unite;

    @Column(nullable = false)
    private boolean active = true;

    @JsonIgnore
    @Column(name = "condition_satisfaite", nullable = false)
    private boolean conditionSatisfaite = false;

    @JsonIgnore
    @Column(name = "derniere_observation")
    private Instant derniereObservation;

    @JsonIgnore
    @Column(name = "dernier_evenement_id", length = 200)
    private String dernierEvenementId;

    @JsonIgnore
    @Column(name = "derniere_notification_observation")
    private Instant derniereNotificationObservation;

    public RegleAlerte() {
    }

    public UUID getId() {
        return id;
    }

    public String getCreateurId() {
        return createurId;
    }

    public void setCreateurId(String createurId) {
        this.createurId = createurId;
    }

    public Long getLocalisationId() {
        return localisationId;
    }

    public void setLocalisationId(Long localisationId) {
        this.localisationId = localisationId;
    }

    public TypeMesure getMesure() {
        return mesure;
    }

    public void setMesure(TypeMesure mesure) {
        this.mesure = mesure;
    }

    public OperateurComparaison getOperateur() {
        return operateur;
    }

    public void setOperateur(OperateurComparaison operateur) {
        this.operateur = operateur;
    }

    public BigDecimal getSeuil() {
        return seuil;
    }

    public void setSeuil(BigDecimal seuil) {
        this.seuil = seuil;
    }

    public String getUnite() {
        return unite;
    }

    public void setUnite(String unite) {
        this.unite = unite;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    @JsonIgnore
    public boolean isConditionSatisfaite() {
        return conditionSatisfaite;
    }

    @JsonIgnore
    public Instant getDerniereObservation() {
        return derniereObservation;
    }

    @JsonIgnore
    public String getDernierEvenementId() {
        return dernierEvenementId;
    }

    @JsonIgnore
    public Instant getDerniereNotificationObservation() {
        return derniereNotificationObservation;
    }

    public void enregistrerEvaluation(
            boolean satisfaite,
            Instant observation,
            String evenementId) {

        this.conditionSatisfaite = satisfaite;
        this.derniereObservation = observation;
        this.dernierEvenementId = evenementId;
    }

    public void enregistrerNotification(Instant observation) {
        this.derniereNotificationObservation = observation;
    }

    public void rearmer() {
        this.conditionSatisfaite = false;
        this.derniereNotificationObservation = null;
    }
}
