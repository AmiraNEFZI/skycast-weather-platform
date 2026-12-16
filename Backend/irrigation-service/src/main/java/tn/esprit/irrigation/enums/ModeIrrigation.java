package tn.esprit.irrigation.enums;

import lombok.Getter;

@Getter
public enum ModeIrrigation {
    GOUTTE(0.9),
    ASPERSION(0.75),
    GRAVITAIRE(0.6);

    private final double rendement;

    ModeIrrigation(double rendement) {
        this.rendement = rendement;
    }
}
