package tn.esprit.notificationalert.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.LocalDateTime;

@JsonIgnoreProperties(ignoreUnknown = true)
public record PrevisionsActualiseesEvent(
        String villeId,
        LocalDateTime synchroniseLe,
        Integer nombrePrevisionsHoraires,
        Integer nombrePrevisionsQuotidiennes) {
}