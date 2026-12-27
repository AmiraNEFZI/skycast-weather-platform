package tn.esprit.notificationalert.dto;

import tn.esprit.notificationalert.Entity.AbonnementAlerte;
import tn.esprit.notificationalert.Entity.CanalNotification;

import java.util.UUID;

public record AbonnementAlerteDto(
        UUID id,
        UUID regleId,
        CanalNotification canal,
        boolean active) {

    public static AbonnementAlerteDto depuis(AbonnementAlerte abonnement) {
        return new AbonnementAlerteDto(
                abonnement.getId(),
                abonnement.getRegle().getId(),
                abonnement.getCanal(),
                abonnement.isActive());
    }

    public static AbonnementAlerteDto parDefaut(
            UUID regleId,
            CanalNotification canal) {
        return new AbonnementAlerteDto(null, regleId, canal, true);
    }
}
