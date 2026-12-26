package tn.esprit.irrigation.consumer;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import tn.esprit.irrigation.service.ParcelleService;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.anyString;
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
    void traiteLeJsonDeMs1SansDependreDuTypeIdDeLEmetteur() {
        MessageProperties properties = new MessageProperties();
        properties.setContentType("application/json");
        properties.setHeader("__TypeId__", "com.ms1.ms1.event.LocationDeletedEvent");
        String json = """
                {"cityId":6,"villeId":"6","cityName":"Sfax","occurredAt":"2026-12-19T21:58:12.574863900Z","nouveauChamp":1}
                """;
        when(parcelleService.terminerParVille("6")).thenReturn(2);

        consumer.villeSupprimee(new Message(json.getBytes(StandardCharsets.UTF_8), properties));

        verify(parcelleService).terminerParVille("6");
    }

    @Test
    void utiliseCityIdSiVilleIdAbsent() {
        String json = """
                {"cityId":6,"cityName":"Sfax","occurredAt":"2026-12-19T21:58:12Z"}
                """;
        when(parcelleService.terminerParVille("6")).thenReturn(1);

        consumer.villeSupprimee(jsonMessage(json));

        verify(parcelleService).terminerParVille("6");
    }

    @Test
    void ignoreUnEvenementSansIdentifiantDeVille() {
        String json = """
                {"cityId":null,"villeId":"  ","cityName":"Sfax"}
                """;

        consumer.villeSupprimee(jsonMessage(json));

        verify(parcelleService, never()).terminerParVille(anyString());
    }

    @Test
    void ignoreUnMessageNull() {
        consumer.villeSupprimee(null);

        verify(parcelleService, never()).terminerParVille(anyString());
    }

    @Test
    void ignoreUnCorpsVide() {
        consumer.villeSupprimee(new Message(new byte[0]));

        verify(parcelleService, never()).terminerParVille(anyString());
    }

    @Test
    void parseVilleId_jsonAvecVilleId() {
        String json = """
                {"cityId":12,"villeId":"sfax","cityName":"Sfax","occurredAt":"2026-12-19T16:00:00Z"}
                """;
        String result = consumer.parseVilleId(json.getBytes(StandardCharsets.UTF_8));
        assertEquals("sfax", result);
    }

    @Test
    void parseVilleId_jsonAvecSeulementCityId() {
        String json = """
                {"cityId":12,"cityName":"Sfax","occurredAt":"2026-12-19T16:00:00Z"}
                """;
        String result = consumer.parseVilleId(json.getBytes(StandardCharsets.UTF_8));
        assertEquals("12", result);
    }

    @Test
    void parseVilleId_jsonVilleIdVide_fallbackCityId() {
        String json = """
                {"cityId":5,"villeId":"","cityName":"Monastir"}
                """;
        String result = consumer.parseVilleId(json.getBytes(StandardCharsets.UTF_8));
        assertEquals("5", result);
    }

    @Test
    void parseVilleId_jsonVilleIdEspaces_fallbackCityId() {
        String json = """
                {"cityId":5,"villeId":"   ","cityName":"Monastir"}
                """;
        String result = consumer.parseVilleId(json.getBytes(StandardCharsets.UTF_8));
        assertEquals("5", result);
    }

    @Test
    void parseVilleId_jsonVilleIdNumerique() {
        String json = """
                {"cityId":5,"villeId":12,"cityName":"Monastir"}
                """;
        String result = consumer.parseVilleId(json.getBytes(StandardCharsets.UTF_8));
        assertEquals("12", result);
    }

    @Test
    void parseVilleId_texteBrut() {
        String text = "tunis";
        String result = consumer.parseVilleId(text.getBytes(StandardCharsets.UTF_8));
        assertEquals("tunis", result);
    }

    @Test
    void parseVilleId_texteBrutAvecGuillemets() {
        String text = "\"sousse\"";
        String result = consumer.parseVilleId(text.getBytes(StandardCharsets.UTF_8));
        assertEquals("sousse", result);
    }

    @Test
    void parseVilleId_texteBrutAvecEspaces() {
        String text = "  marsa  ";
        String result = consumer.parseVilleId(text.getBytes(StandardCharsets.UTF_8));
        assertEquals("marsa", result);
    }

    @Test
    void parseVilleId_jsonInvalide() {
        String json = "{invalid json";
        String result = consumer.parseVilleId(json.getBytes(StandardCharsets.UTF_8));
        assertNull(result);
    }

    @Test
    void parseVilleId_jsonSansVilleIdNiCityId() {
        String json = """
                {"cityName":"Unknown","occurredAt":"2026-12-19T16:00:00Z"}
                """;
        String result = consumer.parseVilleId(json.getBytes(StandardCharsets.UTF_8));
        assertNull(result);
    }

    @Test
    void parseVilleId_vide() {
        String result = consumer.parseVilleId("".getBytes(StandardCharsets.UTF_8));
        assertNull(result);
    }

    @Test
    void parseVilleId_null() {
        String result = consumer.parseVilleId(null);
        assertNull(result);
    }

    @Test
    void parseVilleId_guillemetsSeuls() {
        String text = "\"\"";
        String result = consumer.parseVilleId(text.getBytes(StandardCharsets.UTF_8));
        assertNull(result);
    }

    private static Message jsonMessage(String json) {
        MessageProperties properties = new MessageProperties();
        properties.setContentType("application/json");
        return new Message(json.getBytes(StandardCharsets.UTF_8), properties);
    }
}
