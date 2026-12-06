package tn.esprit.irrigation.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Culture {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    @NotBlank(message = "Le nom est obligatoire")
    private String nom;

    @DecimalMin(value = "0.2", message = "kcInitial doit être entre 0.2 et 0.7")
    @DecimalMax(value = "0.7", message = "kcInitial doit être entre 0.2 et 0.7")
    @NotNull(message = "kcInitial est obligatoire")
    private Double kcInitial;

    @DecimalMin(value = "0.7", message = "kcMilieu doit être entre 0.7 et 1.3")
    @DecimalMax(value = "1.3", message = "kcMilieu doit être entre 0.7 et 1.3")
    @NotNull(message = "kcMilieu est obligatoire")
    private Double kcMilieu;

    @DecimalMin(value = "0.2", message = "kcFin doit être entre 0.2 et 1.0")
    @DecimalMax(value = "1.0", message = "kcFin doit être entre 0.2 et 1.0")
    @NotNull(message = "kcFin est obligatoire")
    private Double kcFin;

    @Min(value = 1, message = "dureeInitialeJ doit être entre 1 et 150")
    @Max(value = 150, message = "dureeInitialeJ doit être entre 1 et 150")
    @NotNull(message = "dureeInitialeJ est obligatoire")
    private Integer dureeInitialeJ;

    @Min(value = 1, message = "dureeDevJ doit être entre 1 et 150")
    @Max(value = 150, message = "dureeDevJ doit être entre 1 et 150")
    @NotNull(message = "dureeDevJ est obligatoire")
    private Integer dureeDevJ;

    @Min(value = 1, message = "dureeMilieuJ doit être entre 1 et 150")
    @Max(value = 150, message = "dureeMilieuJ doit être entre 1 et 150")
    @NotNull(message = "dureeMilieuJ est obligatoire")
    private Integer dureeMilieuJ;

    @Min(value = 1, message = "dureeFinJ doit être entre 1 et 150")
    @Max(value = 150, message = "dureeFinJ doit être entre 1 et 150")
    @NotNull(message = "dureeFinJ est obligatoire")
    private Integer dureeFinJ;

    @DecimalMin(value = "0.2", message = "profondeurRacinesM doit être entre 0.2 et 2.0")
    @DecimalMax(value = "2.0", message = "profondeurRacinesM doit être entre 0.2 et 2.0")
    @NotNull(message = "profondeurRacinesM est obligatoire")
    private Double profondeurRacinesM;

    @DecimalMin(value = "0.3", message = "fractionStress doit être entre 0.3 et 0.7")
    @DecimalMax(value = "0.7", message = "fractionStress doit être entre 0.3 et 0.7")
    @NotNull(message = "fractionStress est obligatoire")
    private Double fractionStress;
}
