package tn.esprit.irrigation.dto;

public record StatsResponse(
        long parcellesActives,
        long villesConcernees,
        long parcellesSousSeuil
) {}
