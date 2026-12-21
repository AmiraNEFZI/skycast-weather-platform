package tn.esprit.irrigation.dto;

import tn.esprit.irrigation.enums.ModeIrrigation;
import tn.esprit.irrigation.enums.Stade;
import tn.esprit.irrigation.enums.StatutParcelle;
import tn.esprit.irrigation.enums.TypeSol;

import java.time.LocalDate;

public record ParcelleResponse(
        Long id,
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
        Double reserveUtileMm,
        Double seuilMm,
        StatutParcelle statut,
        Stade stade,
        Long jourCycle,
        Integer dureeCycle,
        BilanResponse dernierBilan,
        String userId,
        String proprietaireNom,
        String villeNom  // EN DERNIÈRE POSITION
) {}
