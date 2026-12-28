package com.ms1.ms1.dto;

import com.ms1.ms1.model.CityRestriction;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Restriction projection stored in MS1 from MS2's RabbitMQ events.
 *
 * <p>{@code statut} is derived from the restriction dates at read time
 * ({@code ACTIVE}, {@code A_VENIR} or {@code TERMINEE}), matching MS2's business rule.
 * {@code cityName} comes from MS1's own catalogue.</p>
 */
public record CityRestrictionResponse(
        Long restrictionId,
        Long cityId,
        String villeId,
        String cityName,
        LocalDate dateDebut,
        LocalDate dateFin,
        String motif,
        String statut,
        Instant occurredAt
) {
    public static CityRestrictionResponse from(CityRestriction restriction, String cityName, LocalDate today) {
        return new CityRestrictionResponse(
                restriction.getRestrictionId(),
                restriction.getCityId(),
                String.valueOf(restriction.getCityId()),
                cityName,
                restriction.getDateDebut(),
                restriction.getDateFin(),
                restriction.getMotif(),
                statusAt(restriction.getDateDebut(), restriction.getDateFin(), today),
                restriction.getOccurredAt()
        );
    }

    static String statusAt(LocalDate dateDebut, LocalDate dateFin, LocalDate today) {
        if (dateDebut.isAfter(today)) {
            return "A_VENIR";
        }
        if (!dateFin.isBefore(today)) {
            return "ACTIVE";
        }
        return "TERMINEE";
    }
}
