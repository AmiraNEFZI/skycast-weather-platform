package tn.esprit.irrigation.service;

/**
 * Informations d'une ville résolues via MS1 ou fournies par l'utilisateur.
 */
public record VilleInfo(
        String villeId,
        String nom,
        Double latitude,
        Double longitude
) {}
