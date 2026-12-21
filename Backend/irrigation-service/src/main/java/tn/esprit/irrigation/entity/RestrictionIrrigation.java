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
public class RestrictionIrrigation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "villeId est obligatoire")
    private String villeId;

    @Column(length = 150)
    private String villeNom;

    @NotNull(message = "dateDebut est obligatoire")
    private LocalDate dateDebut;

    @NotNull(message = "dateFin est obligatoire")
    private LocalDate dateFin;

    @Size(max = 200, message = "Le motif ne peut pas dépasser 200 caractères")
    @NotBlank(message = "Le motif est obligatoire")
    private String motif;

    @NotBlank(message = "creePar est obligatoire")
    private String creePar;
}
