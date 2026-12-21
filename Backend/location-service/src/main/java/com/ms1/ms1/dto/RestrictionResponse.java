package com.ms1.ms1.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.LocalDate;

/**
 * Subset of MS2's {@code RestrictionResponse} consumed through OpenFeign.
 *
 * <p>Deserialization is tolerant to additive fields ({@code ignoreUnknown = true}), as required
 * by the team contract for all cross-service communication.</p>
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record RestrictionResponse(
        Long id,
        String villeId,
        LocalDate dateDebut,
        LocalDate dateFin,
        String motif,
        String creePar,
        String statut
) {
}
