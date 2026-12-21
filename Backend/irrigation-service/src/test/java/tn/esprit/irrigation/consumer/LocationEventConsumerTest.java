package tn.esprit.irrigation.consumer;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tn.esprit.irrigation.service.ParcelleService;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

class LocationEventConsumerTest {

    private LocationEventConsumer consumer;

    @BeforeEach
    void setUp() {
        ParcelleService parcelleService = mock(ParcelleService.class);
        consumer = new LocationEventConsumer(parcelleService);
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
}
