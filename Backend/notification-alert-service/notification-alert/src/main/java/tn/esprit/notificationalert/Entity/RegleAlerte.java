package tn.esprit.notificationalert.Entity;

import jakarta.persistence.*;
import tn.esprit.notificationalert.Entity.enums.TypeMesure;
import tn.esprit.notificationalert.Entity.enums.OperateurComparaison;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "regles_alerte")
public class RegleAlerte {

    @OneToMany(mappedBy = "regle", cascade = CascadeType.REMOVE, orphanRemoval = true)
    private Set<AbonnementAlerte> abonnements = new HashSet<>();

    @Id
    @GeneratedValue(strategy = GenerationType.UUID) // every Alerte has its own unique UUID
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

    public String getCreateurId() {
        return createurId;
    }

    public Long getLocalisationId() {
        return localisationId;
    }

    public TypeMesure getMesure() {
        return mesure;
    }

    public OperateurComparaison getOperateur() {
        return operateur;
    }

    public BigDecimal getSeuil() {
        return seuil;
    }

    public String getUnite() {
        return unite;
    }

    public UUID getId() {
        return id;
    }

    public boolean isActive() {
        return active;
    }

    public void setCreateurId(String createurId) {
        this.createurId = createurId;
    }

    public void setLocalisationId(Long localisationId) {
        this.localisationId = localisationId;
    }

    public void setMesure(TypeMesure mesure) {
        this.mesure = mesure;
    }

    public void setOperateur(OperateurComparaison operateur) {
        this.operateur = operateur;
    }

    public void setSeuil(BigDecimal seuil) {
        this.seuil = seuil;
    }

    public void setUnite(String unite) {
        this.unite = unite;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public RegleAlerte() {
    }
}
