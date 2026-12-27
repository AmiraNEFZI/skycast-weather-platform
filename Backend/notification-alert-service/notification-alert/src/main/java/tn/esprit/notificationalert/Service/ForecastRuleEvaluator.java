package tn.esprit.notificationalert.Service;

import org.springframework.stereotype.Service;
import tn.esprit.notificationalert.Entity.RegleAlerte;
import tn.esprit.notificationalert.Entity.enums.TypeMesure;
import tn.esprit.notificationalert.forecast.EvaluationPrevision;
import tn.esprit.notificationalert.forecast.PrevisionHoraire;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static tn.esprit.notificationalert.forecast.EvaluationPrevision.Etat.*;

@Service
public class ForecastRuleEvaluator {

    public EvaluationPrevision evaluer(
            RegleAlerte regle,
            List<PrevisionHoraire> previsions,
            LocalDateTime instantEvaluation) {

        verifier(regle, previsions, instantEvaluation);

        if (!regle.isActive()) {
            return new EvaluationPrevision(
                    INDETERMINEE,
                    null,
                    null,
                    "Règle désactivée.");
        }

        LocalDateTime debut =
                instantEvaluation.truncatedTo(ChronoUnit.HOURS);

        if (instantEvaluation.isAfter(debut)) {
            debut = debut.plusHours(1);
        }

        boolean complete = true;
        String villeId = regle.getLocalisationId().toString();

        for (int i = 0; i < 24; i++) {
            LocalDateTime heure = debut.plusHours(i);

            List<PrevisionHoraire> candidates = previsions.stream()
                    .filter(p -> p != null)
                    .filter(p -> villeId.equals(p.villeId()))
                    .filter(p -> heure.equals(p.dateHeure()))
                    .toList();

            // Une heure manquante ou dupliquée ne permet pas
            // de conclure que la condition est fausse.
            if (candidates.size() != 1) {
                complete = false;
                continue;
            }

            BigDecimal valeur = extraire(
                    candidates.get(0),
                    regle.getMesure());

            if (valeur == null) {
                complete = false;
                continue;
            }

            if (correspond(regle, valeur)) {
                return new EvaluationPrevision(
                        SATISFAITE,
                        heure,
                        valeur,
                        "Au moins une heure satisfait la règle.");
            }
        }

        if (!complete) {
            return new EvaluationPrevision(
                    INDETERMINEE,
                    null,
                    null,
                    "Couverture horaire incomplète "
                            + "ou mesure indisponible.");
        }

        return new EvaluationPrevision(
                NON_SATISFAITE,
                null,
                null,
                "Aucune des 24 heures ne satisfait la règle.");
    }

    private BigDecimal extraire(
            PrevisionHoraire prevision,
            TypeMesure mesure) {

        if (mesure == TypeMesure.TEMPERATURE) {
            return prevision.temperature();
        }

        Integer probabilite = prevision.probabilitePluie();

        if (probabilite == null
                || probabilite < 0
                || probabilite > 100) {

            return null;
        }

        return BigDecimal.valueOf(probabilite);
    }

    private boolean correspond(
            RegleAlerte regle,
            BigDecimal valeur) {

        int comparaison = valeur.compareTo(regle.getSeuil());

        return switch (regle.getOperateur()) {
            case SUPERIEUR -> comparaison > 0;
            case SUPERIEUR_OU_EGAL -> comparaison >= 0;
            case INFERIEUR -> comparaison < 0;
            case INFERIEUR_OU_EGAL -> comparaison <= 0;
        };
    }

    private void verifier(
            RegleAlerte regle,
            List<PrevisionHoraire> previsions,
            LocalDateTime instantEvaluation) {

        if (regle == null
                || previsions == null
                || instantEvaluation == null) {

            throw new IllegalArgumentException(
                    "Règle, prévisions et instant "
                            + "d'évaluation obligatoires.");
        }

        if (regle.getLocalisationId() == null
                || regle.getLocalisationId() <= 0
                || regle.getOperateur() == null
                || regle.getSeuil() == null) {

            throw new IllegalArgumentException("Règle invalide.");
        }

        if (regle.getMesure() != TypeMesure.TEMPERATURE
                && regle.getMesure() != TypeMesure.PROBABILITE_PLUIE) {

            throw new IllegalArgumentException(
                    "Seules TEMPERATURE et PROBABILITE_PLUIE "
                            + "sont acceptées.");
        }
    }
}