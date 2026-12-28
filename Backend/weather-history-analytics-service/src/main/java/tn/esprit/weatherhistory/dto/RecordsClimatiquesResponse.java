package tn.esprit.weatherhistory.dto;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDate;

/**
 * Records climatiques absolus observés pour une ville sur tout son historique disponible.
 * En cas d'égalité, la date la plus ancienne est conservée.
 */
public record RecordsClimatiquesResponse(
        String villeId,
        String villeNom,

        @JsonFormat(pattern = "yyyy-MM-dd")
        LocalDate dateDebut,

        @JsonFormat(pattern = "yyyy-MM-dd")
        LocalDate dateFin,

        int nbObservations,

        JourRecord tempMaxRecord,
        JourRecord tempMinRecord,
        JourRecord pluieMaxRecord,
        JourRecord ventMaxRecord,
        JourRecord humiditeMaxRecord
) {
    public record JourRecord(
            @JsonFormat(pattern = "yyyy-MM-dd")
            LocalDate date,
            Double valeur
    ) {
    }
}
