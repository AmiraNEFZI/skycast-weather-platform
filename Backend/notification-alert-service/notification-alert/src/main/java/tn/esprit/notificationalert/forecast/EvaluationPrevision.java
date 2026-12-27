package tn.esprit.notificationalert.forecast;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record EvaluationPrevision(
        Etat etat,
        LocalDateTime heureCorrespondante,
        BigDecimal valeur,
        String explication) {

    public enum Etat {
        SATISFAITE,
        NON_SATISFAITE,
        INDETERMINEE
    }
}