package tn.esprit.notificationalert.Consumer;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import tn.esprit.notificationalert.Service.AlertEventPublisher;
import tn.esprit.notificationalert.Service.LocationDeletedService;
import tn.esprit.notificationalert.event.LocationDeletedEvent;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class LocationDeletedConsumerTests {

    private final LocationDeletedService service =
            mock(LocationDeletedService.class);
    private final AlertEventPublisher publisher =
            mock(AlertEventPublisher.class);
    private final LocationDeletedConsumer consumer =
            new LocationDeletedConsumer(service, publisher);

    @Test
    void traiteEvenementAvecCityId() {
        when(service.supprimerPourVille(1L)).thenReturn(
                new LocationDeletedService.ResultatSuppressionVille(2, 1));

        consumer.recevoir(new LocationDeletedEvent(
                1L, "1", "Tunis", Instant.parse("2026-12-28T00:00:00Z")));

        verify(service).supprimerPourVille(1L);
        verify(publisher).publierTraitementNotification(
                1L, "1", "PROCESSED");
    }

    @Test
    void retombeSurVilleIdNumeriqueQuandCityIdAbsent() {
        when(service.supprimerPourVille(8L)).thenReturn(
                new LocationDeletedService.ResultatSuppressionVille(0, 0));

        consumer.recevoir(new LocationDeletedEvent(
                null, "8", "Nabeul", Instant.parse("2026-12-28T00:00:00Z")));

        verify(service).supprimerPourVille(8L);
    }

    @Test
    void rejetteSansRequeueUnEvenementSansIdentifiantValide() {
        assertThrows(AmqpRejectAndDontRequeueException.class, () ->
                consumer.recevoir(new LocationDeletedEvent(
                        null, "sfax", "Sfax", Instant.now())));
        verifyNoInteractions(service);
    }

    @Test
    void litLeContratJsonPublieParMs1() throws Exception {
        String message = """
                {
                  "cityId": 1,
                  "villeId": "1",
                  "cityName": "Tunis",
                  "occurredAt": "2026-12-28T00:49:46.900Z"
                }
                """;

        LocationDeletedEvent event = JsonMapper.builder().build()
                .readValue(message, LocationDeletedEvent.class);

        assertEquals(1L, event.cityId());
        assertEquals("1", event.villeId());
        assertEquals("Tunis", event.cityName());
        assertEquals(
                Instant.parse("2026-12-28T00:49:46.900Z"),
                event.occurredAt());
    }
}
