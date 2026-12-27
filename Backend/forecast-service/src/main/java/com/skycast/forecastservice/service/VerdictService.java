package com.skycast.forecastservice.service;

import com.skycast.forecastservice.document.PrevisionQuotidienne;
import com.skycast.forecastservice.enums.ConditionMeteo;
import com.skycast.forecastservice.enums.TypeActivite;
import com.skycast.forecastservice.enums.VerdictActivite;
import org.springframework.stereotype.Service;

/**
 * Calcule le verdict météo d'une activité planifiée à partir de la prévision quotidienne.
 *
 * Règles (spécification MS3) :
 *  - INDETERMINE   : aucune prévision disponible
 *  - DEFAVORABLE   : condition == PLUIE
 *  - A_SURVEILLER  : tempMax > 35 °C
 *                    tempMin < 3 °C
 *                    activité PLAGE et tempMax < 22 °C
 *  - FAVORABLE     : sinon
 */
@Service
public class VerdictService {

    public VerdictActivite calculer(PrevisionQuotidienne prevision, TypeActivite typeActivite) {
        if (prevision == null) {
            return VerdictActivite.INDETERMINE;
        }

        // DEFAVORABLE – pluie
        if (ConditionMeteo.PLUIE.equals(prevision.getCondition())) {
            return VerdictActivite.DEFAVORABLE;
        }

        // A_SURVEILLER – chaleur extrême
        if (prevision.getTemperatureMax() != null && prevision.getTemperatureMax() > 35.0) {
            return VerdictActivite.A_SURVEILLER;
        }

        // A_SURVEILLER – froid extrême
        if (prevision.getTemperatureMin() != null && prevision.getTemperatureMin() < 3.0) {
            return VerdictActivite.A_SURVEILLER;
        }

        // A_SURVEILLER – plage trop froide
        if (TypeActivite.PLAGE.equals(typeActivite)
                && prevision.getTemperatureMax() != null
                && prevision.getTemperatureMax() < 22.0) {
            return VerdictActivite.A_SURVEILLER;
        }

        return VerdictActivite.FAVORABLE;
    }

    /**
     * Génère un résumé lisible du verdict.
     */
    public String genererResume(VerdictActivite verdict, PrevisionQuotidienne prevision, TypeActivite typeActivite) {
        return switch (verdict) {
            case INDETERMINE -> "Aucune prévision disponible pour évaluer cette activité.";
            case DEFAVORABLE -> "Pluie prévue ce jour – activité déconseillée.";
            case A_SURVEILLER -> buildASurveillerResume(prevision, typeActivite);
            case FAVORABLE -> "Conditions météo favorables pour votre activité.";
        };
    }

    private String buildASurveillerResume(PrevisionQuotidienne prevision, TypeActivite typeActivite) {
        if (prevision == null) return "Conditions à surveiller.";

        if (prevision.getTemperatureMax() != null && prevision.getTemperatureMax() > 35.0) {
            return String.format("Chaleur élevée prévue (%.1f °C) – hydratation conseillée.", prevision.getTemperatureMax());
        }
        if (prevision.getTemperatureMin() != null && prevision.getTemperatureMin() < 3.0) {
            return String.format("Températures basses prévues (min %.1f °C) – équipement chaud recommandé.", prevision.getTemperatureMin());
        }
        if (TypeActivite.PLAGE.equals(typeActivite) && prevision.getTemperatureMax() != null) {
            return String.format("Température insuffisante pour la plage (max %.1f °C).", prevision.getTemperatureMax());
        }
        return "Conditions à surveiller.";
    }
}
