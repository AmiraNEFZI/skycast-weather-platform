package tn.esprit.irrigation.enums;

import lombok.Getter;

@Getter
public enum TypeSol {
    SABLEUX(60),
    LIMONEUX(100),
    ARGILEUX(130);

    private final int capacite; // mm d'eau par mètre

    TypeSol(int capacite) {
        this.capacite = capacite;
    }
}
