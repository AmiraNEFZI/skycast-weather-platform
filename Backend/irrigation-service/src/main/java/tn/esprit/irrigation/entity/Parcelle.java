package tn.esprit.irrigation.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import tn.esprit.irrigation.enums.ModeIrrigation;
import tn.esprit.irrigation.enums.StatutParcelle;
import tn.esprit.irrigation.enums.TypeSol;

import java.time.LocalDate;

@Entity
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Parcelle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "userId est obligatoire")
    private String userId;

    @Column(length = 150)
    private String proprietaireNom;

    @NotBlank(message = "villeId est obligatoire")
    private String villeId;

    @Column(length = 150)
    private String villeNom;

    @NotNull(message = "latitude est obligatoire")
    private Double latitude;

    @NotNull(message = "longitude est obligatoire")
    private Double longitude;

    @NotBlank(message = "Le nom de la parcelle est obligatoire")
    private String nom;

    @DecimalMin(value = "0.01", message = "surfaceHa doit être entre 0.01 et 1000")
    @DecimalMax(value = "1000", message = "surfaceHa doit être entre 0.01 et 1000")
    @NotNull(message = "surfaceHa est obligatoire")
    private Double surfaceHa;

    @NotNull(message = "dateSemis est obligatoire")
    private LocalDate dateSemis;

    @Enumerated(EnumType.STRING)
    @NotNull(message = "typeSol est obligatoire")
    private TypeSol typeSol;

    @Enumerated(EnumType.STRING)
    @NotNull(message = "modeIrrigation est obligatoire")
    private ModeIrrigation modeIrrigation;

    @DecimalMin(value = "1", message = "debitPompeM3h doit être entre 1 et 500")
    @DecimalMax(value = "500", message = "debitPompeM3h doit être entre 1 et 500")
    @NotNull(message = "debitPompeM3h est obligatoire")
    private Double debitPompeM3h;

    // Calculée automatiquement
    private Double reserveUtileMm;

    @Enumerated(EnumType.STRING)
    private StatutParcelle statut = StatutParcelle.ACTIVE;

    @ManyToOne(optional = false)
    @JoinColumn(name = "culture_id", nullable = false)
    @NotNull(message = "culture est obligatoire")
    private Culture culture;
}
