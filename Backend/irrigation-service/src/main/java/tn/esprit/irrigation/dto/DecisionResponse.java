package tn.esprit.irrigation.dto;

public record DecisionResponse(
        Long parcelleId,
        String decision,
        Double reserveMm,
        Double seuilMm,
        Integer tauxRemplissage,
        String prevision,
        Integer probabilitePluie,
        Double besoinMm,
        Double volumeM3,
        Double dureeH,
        String fenetre,
        boolean repartirSur2Jours,
        RestrictionResponse restriction,
        String message
) {}
