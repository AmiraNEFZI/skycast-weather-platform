package tn.esprit.irrigation.dto;

import tn.esprit.irrigation.enums.ModeIrrigation;
import tn.esprit.irrigation.enums.StatutParcelle;
import tn.esprit.irrigation.enums.TypeSol;

import java.time.LocalDate;

/**
 * DTO pour la vue admin des parcelles (tous utilisateurs).
 * Enrichi avec le userId et proprietaireNom par rapport à ParcelleResponse.
 */
public record AdminParcelleResponse(
        Long id,
        String userId,
        String nom,
        String villeId,
        Double latitude,
        Double longitude,
        Long cultureId,
        String cultureNom,
        Double surfaceHa,
        LocalDate dateSemis,
        TypeSol typeSol,
        ModeIrrigation modeIrrigation,
        Double debitPompeM3h,
        StatutParcelle statut,
        Double reserveMm,
        Integer tauxRemplissage,
        BilanResponse dernierBilan,
        String proprietaireNom,
        String villeNom  // EN DERNIÈRE POSITION
) {
}
