package tn.esprit.irrigation.consumer;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import tn.esprit.irrigation.config.RabbitMQConfig;
import tn.esprit.irrigation.event.LocationDeletedEvent;
import tn.esprit.irrigation.service.ParcelleService;

import java.nio.charset.StandardCharsets;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LocationEventConsumerTest {

    private ParcelleService parcelleService;
    private LocationEventConsumer consumer;

    @BeforeEach
    void setUp() {
        parcelleService = mock(ParcelleService.class);
        consumer = new LocationEventConsumer(parcelleService);
    }

    @Test
    void litLeJsonDeMs1SansDependreDeSaClasseJava() {
        MessageProperties properties = new MessageProperties();
        properties.setContentType("application/json");
        properties.setHeader("__TypeId__", "com.ms1.ms1.event.LocationDeletedEvent");
        properties.setInferredArgumentType(LocationDeletedEvent.class);
        String json = """
                {"cityId":6,"villeId":"6","cityName":"Sfax","occurredAt":"2026-12-19T21:58:12.574863900Z","nouveauChamp":1}
                """;

        Object event = new RabbitMQConfig().jsonMessageConverter()
                .fromMessage(new Message(json.getBytes(StandardCharsets.UTF_8), properties));

        assertEquals(
                new LocationDeletedEvent(6L, "6", "Sfax", Instant.parse("2026-12-19T21:58:12.574863900Z")),
                event);
    }

    @Test
    void termineLesParcellesDeLaVilleSupprimee() {
        when(parcelleService.terminerParVille("6")).thenReturn(2);

        consumer.onLocationDeleted(
                new LocationDeletedEvent(6L, "6", "Sfax", Instant.parse("2026-12-19T21:58:12Z")));

        verify(parcelleService).terminerParVille("6");
    }

    @Test
    void utiliseCityIdSiVilleIdAbsent() {
        when(parcelleService.terminerParVille("6")).thenReturn(1);

        consumer.onLocationDeleted(
                new LocationDeletedEvent(6L, null, "Sfax", Instant.parse("2026-12-19T21:58:12Z")));

        verify(parcelleService).terminerParVille("6");
    }

    @Test
    void ignoreUnEvenementSansIdentifiantDeVille() {
        consumer.onLocationDeleted(new LocationDeletedEvent(null, "  ", "Sfax", Instant.now()));

        verify(parcelleService, never()).terminerParVille(org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void ignoreUnEvenementNull() {
        consumer.onLocationDeleted(null);

        verify(parcelleService, never()).terminerParVille(org.mockito.ArgumentMatchers.anyString());
    }
}
