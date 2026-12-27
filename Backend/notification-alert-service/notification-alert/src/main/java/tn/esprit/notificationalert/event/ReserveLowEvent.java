package tn.esprit.notificationalert.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ReserveLowEvent(
        String userId,
        Long parcelleId,
        String nomParcelle,
        BigDecimal reserveMm,
        BigDecimal seuilMm,
        Integer tauxRemplissage,
        LocalDate date,
        Instant occurredAt
) {
}