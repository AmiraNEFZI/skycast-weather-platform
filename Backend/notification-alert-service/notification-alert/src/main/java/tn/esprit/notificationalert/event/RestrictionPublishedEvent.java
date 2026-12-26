package tn.esprit.notificationalert.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record RestrictionPublishedEvent(
        Long restrictionId,
        String villeId,
        String villeNom,
        LocalDate dateDebut,
        LocalDate dateFin,
        String motif,
        List<String> userIds,
        Instant occurredAt
) {
}