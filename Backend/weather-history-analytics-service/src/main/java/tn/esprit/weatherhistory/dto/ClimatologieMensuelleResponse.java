package tn.esprit.weatherhistory.dto;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDate;
import java.util.List;

/**
 * Climatologie mensuelle (normales saisonnières) pour une ville sur une période.
 * Les températures, le vent et l'humidité sont moyennés sur toutes les observations du mois.
 * Les précipitations et le nombre de jours de pluie sont d'abord totalisés par mois/année,
 * puis moyennés sur les années observées pour ce mois.
 */
public record ClimatologieMensuelleResponse(
        String villeId,
        String villeNom,

        @JsonFormat(pattern = "yyyy-MM-dd")
        LocalDate dateDebut,

        @JsonFormat(pattern = "yyyy-MM-dd")
        LocalDate dateFin,

        Integer nbAnnees,
        Integer nbObservations,

        String moisPlusChaud,
        String moisPlusFroid,
        String moisPlusPluvieux,
        String moisPlusSec,

        List<MoisClimatologie> mois
) {
    public record MoisClimatologie(
            int mois,
            String libelle,
            int nbObservations,
            int nbAnneesObservees,
            Double tempMinMoyenne,
            Double tempMaxMoyenne,
            Double tempMoyenne,
            Double precipitationMoyenneMm,
            Double nbJoursPluieMoyen,
            Double ventMaxMoyenKmh,
            Double humiditeMoyennePct
    ) {
    }
}
