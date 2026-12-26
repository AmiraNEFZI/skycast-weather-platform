package tn.esprit.irrigation.dto;

import java.time.LocalDate;

public record RestrictionResponse(
        Long id,
        String villeId,
        LocalDate dateDebut,
        LocalDate dateFin,
        String motif,
        String creePar,
        String statut,
        String villeNom  // EN DERNIÈRE POSITION
) {}
