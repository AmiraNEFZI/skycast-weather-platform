package tn.esprit.notificationalert.event;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PrevisionsActualiseesEventTests {

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    @Test
    void litLesHorodatagesUtcDuContratMs3() throws Exception {
        String message = """
                {
                  "cityId": 8,
                  "villeId": "8",
                  "cityName": "Nabeul",
                  "synchroniseLe": "2026-12-27T02:00:00Z",
                  "nombrePrevisionsHoraires": 168,
                  "nombrePrevisionsQuotidiennes": 7,
                  "occurredAt": "2026-12-27T02:00:00Z"
                }
                """;

        PrevisionsActualiseesEvent event = jsonMapper.readValue(
                message,
                PrevisionsActualiseesEvent.class);

        assertEquals(8L, event.cityId());
        assertEquals("8", event.villeId());
        assertEquals("Nabeul", event.cityName());
        assertEquals(
                Instant.parse("2026-12-27T02:00:00Z"),
                event.synchroniseLe());
        assertEquals(168, event.nombrePrevisionsHoraires());
        assertEquals(7, event.nombrePrevisionsQuotidiennes());
        assertEquals(
                Instant.parse("2026-12-27T02:00:00Z"),
                event.occurredAt());
    }
}
