package tn.esprit.notificationalert.dto;

import tn.esprit.notificationalert.Entity.AbonnementAlerte;
import tn.esprit.notificationalert.Entity.CanalNotification;

import java.util.UUID;

public record AbonnementAlerteDto(
        UUID id,
        UUID regleId,
        CanalNotification canal) {

    public static AbonnementAlerteDto depuis(AbonnementAlerte abonnement) {
        return new AbonnementAlerteDto(
                abonnement.getId(),
                abonnement.getRegle().getId(),
                abonnement.getCanal());
    }
}
