package tn.esprit.irrigation.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import tn.esprit.irrigation.enums.Stade;

import java.time.LocalDate;

@Entity
@Data
@NoArgsConstructor
@AllArgsConstructor
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"parcelle_id", "date_bilan"}))
public class BilanHydrique {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "parcelle_id", nullable = false)
    private Parcelle parcelle;

    @Column(name = "date_bilan", nullable = false)
    private LocalDate dateBilan;

    @Enumerated(EnumType.STRING)
    private Stade stade;

    private Double et0Mm;
    private Double kc;
    private Double etcMm;
    private Double pluieMm;
    private Double irrigationMm;
    private Double drainageMm;
    private Double reserveMm;
    private Integer tauxRemplissage;
    private Double autonomieJours; // nullable
}
