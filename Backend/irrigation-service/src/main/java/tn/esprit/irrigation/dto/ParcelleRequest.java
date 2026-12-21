package tn.esprit.irrigation.dto;

import jakarta.validation.constraints.*;
import lombok.Data;
import tn.esprit.irrigation.enums.ModeIrrigation;
import tn.esprit.irrigation.enums.TypeSol;

import java.time.LocalDate;

@Data
public class ParcelleRequest {

    @NotBlank(message = "Le nom de la parcelle est obligatoire")
    private String nom;

    @NotBlank(message = "villeId est obligatoire")
    private String villeId;

    // Optionnel : nom de la ville fourni par le frontend (utilisé si MS1 désactivé)
    private String villeNom;

    @NotNull(message = "latitude est obligatoire")
    private Double latitude;

    @NotNull(message = "longitude est obligatoire")
    private Double longitude;

    @NotNull(message = "culture est obligatoire")
    private Long cultureId;

    @NotNull(message = "surfaceHa est obligatoire")
    @DecimalMin(value = "0.01", message = "surfaceHa doit être entre 0.01 et 1000")
    @DecimalMax(value = "1000", message = "surfaceHa doit être entre 0.01 et 1000")
    private Double surfaceHa;

    @NotNull(message = "dateSemis est obligatoire")
    @PastOrPresent(message = "La date de semis ne peut pas être dans le futur")
    private LocalDate dateSemis;

    @NotNull(message = "typeSol est obligatoire")
    private TypeSol typeSol;

    @NotNull(message = "modeIrrigation est obligatoire")
    private ModeIrrigation modeIrrigation;

    @NotNull(message = "debitPompeM3h est obligatoire")
    @DecimalMin(value = "1", message = "debitPompeM3h doit être entre 1 et 500")
    @DecimalMax(value = "500", message = "debitPompeM3h doit être entre 1 et 500")
    private Double debitPompeM3h;
}
