package tn.esprit.notificationalert.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@JsonIgnoreProperties(ignoreUnknown = true)
public record BilanComputedEvent(
        Long parcelleId,
        String userId,
        String villeId,
        String villeNom,
        String culture,
        LocalDate date,
        BigDecimal et0Mm,
        BigDecimal pluieMm,
        BigDecimal etcMm,
        BigDecimal irrigationMm,
        BigDecimal reserveMm,
        Integer tauxRemplissage,
        Instant occurredAt
) {
}