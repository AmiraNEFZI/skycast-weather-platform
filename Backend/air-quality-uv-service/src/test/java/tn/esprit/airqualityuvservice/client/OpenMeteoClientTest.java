package tn.esprit.airqualityuvservice.client;

import org.junit.jupiter.api.Test;
import tn.esprit.airqualityuvservice.client.dto.OpenMeteoResponse;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import tn.esprit.airqualityuvservice.client.dto.OpenMeteoHourlyResponse;

class OpenMeteoClientTest {

    @Test
    void testGetCurrentAirQuality() {

        OpenMeteoClient client = new OpenMeteoClient(
                "https://air-quality-api.open-meteo.com/v1/air-quality"
        );

        OpenMeteoResponse response =
                client.getCurrentAirQuality(36.8065, 10.1815);

        assertNotNull(response);
        assertNotNull(response.getCurrent());

        System.out.println(response.getCurrent());
    }
    @Test
    void testGetHourlyAirQuality() {
        OpenMeteoClient client = new OpenMeteoClient(
                "https://air-quality-api.open-meteo.com/v1/air-quality"
        );

        OpenMeteoHourlyResponse response =
                client.getHourlyAirQuality(36.8065, 10.1815);

        assertNotNull(response);
        assertNotNull(response.getHourly());
        assertNotNull(response.getHourly().getTime());
        assertNotNull(response.getHourly().getUsAqi());
        assertNotNull(response.getHourly().getPm25());
        assertNotNull(response.getHourly().getPm10());
        assertNotNull(response.getHourly().getUvIndex());

        System.out.println(
                "Nombre d'heures reçues : " + response.getHourly().getTime().size()
        );
    }
}