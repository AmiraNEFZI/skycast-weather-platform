package tn.esprit.irrigation.dto;

import tn.esprit.irrigation.enums.Stade;

import java.time.LocalDate;

public record RapportResponse(
        Long parcelleId,
        String nomParcelle,
        String cultureNom,
        LocalDate dateSemis,
        long jourCycle,
        int dureeCycle,
        Stade stadeActuel,
        int nbJoursBilan,
        double totalEtcMm,
        double totalPluieMm,
        double totalIrrigationMm,
        double totalDrainageMm,
        double totalVolumeM3Irrigue,
        int joursSousSeuil,
        double tauxMoyen
) {}
