package tn.esprit.weatherhistory.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;

import java.time.LocalDate;

/**
 * Requête d'import de données historiques depuis Open-Meteo Archive
 */
public record ImportRequest(
        
        @NotBlank(message = "L'identifiant de ville est obligatoire")
        String villeId,
        
        @NotNull(message = "La date de début est obligatoire")
        @PastOrPresent(message = "La date de début ne peut pas être dans le futur")
        @JsonFormat(pattern = "yyyy-MM-dd")
        LocalDate dateDebut,
        
        @NotNull(message = "La date de fin est obligatoire")
        @PastOrPresent(message = "La date de fin ne peut pas être dans le futur")
        @JsonFormat(pattern = "yyyy-MM-dd")
        LocalDate dateFin
) {
    /**
     * Validation métier : dateDebut <= dateFin
     */
    public boolean isPeriodeValide() {
        if (dateDebut != null && dateFin != null) {
            return !dateDebut.isAfter(dateFin);
        }
        return true;
    }
}
