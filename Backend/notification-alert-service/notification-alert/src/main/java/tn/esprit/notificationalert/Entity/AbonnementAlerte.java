package tn.esprit.notificationalert.Entity;

import jakarta.persistence.*;

import java.util.UUID;

@Entity
@Table(
        name = "abonnements_alertes",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_abonnement_regle_canal",
                columnNames = {"regle_id", "canal"}
        )
)
public class AbonnementAlerte {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "regle_id", nullable = false)
    private RegleAlerte regle;

    @Enumerated(EnumType.STRING)
    @Column(name = "canal", nullable = false, length = 20)
    private CanalNotification canal;

    // Nullable for rows created before this column existed; null means active.
    @Column(name = "active")
    private Boolean active = true;

    @Column(name = "courriel_destinataire", length = 320)
    private String courrielDestinataire;

    protected AbonnementAlerte() {
    }

    public AbonnementAlerte(RegleAlerte regle, CanalNotification canal) {
        this.regle = regle;
        this.canal = canal;
    }

    public UUID getId() {
        return id;
    }

    public RegleAlerte getRegle() {
        return regle;
    }

    public CanalNotification getCanal() {
        return canal;
    }

    public boolean isActive() {
        return active == null || active;
    }

    public String getCourrielDestinataire() {
        return courrielDestinataire;
    }

    public void setCourrielDestinataire(String courrielDestinataire) {
        this.courrielDestinataire = courrielDestinataire;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
