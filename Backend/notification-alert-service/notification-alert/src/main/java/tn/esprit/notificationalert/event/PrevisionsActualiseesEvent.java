package tn.esprit.notificationalert.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;

@JsonIgnoreProperties(ignoreUnknown = true)
public record PrevisionsActualiseesEvent(
        Long cityId,
        String villeId,
        String cityName,
        Instant synchroniseLe,
        Integer nombrePrevisionsHoraires,
        Integer nombrePrevisionsQuotidiennes,
        Instant occurredAt) {
}
