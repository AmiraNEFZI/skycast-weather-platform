package tn.esprit.irrigation.dto;

import tn.esprit.irrigation.enums.Stade;

import java.time.LocalDate;

public record BilanResponse(
        Long id,
        Long parcelleId,
        LocalDate dateBilan,
        Stade stade,
        Double et0Mm,
        Double kc,
        Double etcMm,
        Double pluieMm,
        Double irrigationMm,
        Double drainageMm,
        Double reserveMm,
        Integer tauxRemplissage,
        Double autonomieJours
) {}
