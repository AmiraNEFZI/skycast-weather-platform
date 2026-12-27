package tn.esprit.notificationalert.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;

@JsonIgnoreProperties(ignoreUnknown = true)
public record PrevisionsActualiseesEvent(
        String villeId,
        Instant synchroniseLe,
        Integer nombrePrevisionsHoraires,
        Integer nombrePrevisionsQuotidiennes) {
}