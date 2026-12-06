package tn.esprit.irrigation.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Entity
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Irrigation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "parcelle_id", nullable = false)
    private Parcelle parcelle;

    @NotNull(message = "dateIrrigation est obligatoire")
    private LocalDate dateIrrigation;

    @DecimalMin(value = "0.1", message = "dureeH doit être entre 0.1 et 24")
    @DecimalMax(value = "24", message = "dureeH doit être entre 0.1 et 24")
    @NotNull(message = "dureeH est obligatoire")
    private Double dureeH;

    // Calculés automatiquement
    private Double volumeM3;
    private Double quantiteMm;
}
