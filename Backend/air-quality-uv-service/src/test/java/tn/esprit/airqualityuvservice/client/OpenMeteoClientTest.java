package tn.esprit.airqualityuvservice.client;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import tn.esprit.airqualityuvservice.client.dto.OpenMeteoHourlyResponse;
import tn.esprit.airqualityuvservice.client.dto.OpenMeteoResponse;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class OpenMeteoClientTest {

    private static HttpServer server;
    private static String baseUrl;

    @BeforeAll
    static void startFakeOpenMeteo() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/air-quality", exchange -> {
            String query = exchange.getRequestURI().getQuery();
            String body;

            if (query != null && query.contains("current=")) {
                body = """
                        {"current":{"time":"2026-12-27T13:00","us_aqi":55,"pm2_5":12.5,"pm10":20.0,"uv_index":1.5}}
                        """;
            } else {
                body = """
                        {"hourly":{"time":["2026-12-27T12:00","2026-12-27T13:00"],"us_aqi":[50,55],"pm2_5":[11.0,12.5],"pm10":[19.0,20.0],"uv_index":[1.0,1.5]}}
                        """;
            }

            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        });
        server.start();
        baseUrl = "http://127.0.0.1:" + server.getAddress().getPort() + "/v1/air-quality";
    }

    @AfterAll
    static void stopFakeOpenMeteo() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void testGetCurrentAirQuality() {
        OpenMeteoClient client = new OpenMeteoClient(baseUrl);

        OpenMeteoResponse response =
                client.getCurrentAirQuality(36.8065, 10.1815);

        assertNotNull(response);
        assertNotNull(response.getCurrent());
        assertEquals("2026-12-27T13:00", response.getCurrent().getTime());
        assertEquals(55, response.getCurrent().getUsAqi());
        assertEquals(12.5, response.getCurrent().getPm25());
        assertEquals(20.0, response.getCurrent().getPm10());
        assertEquals(1.5, response.getCurrent().getUvIndex());
    }

    @Test
    void testGetHourlyAirQuality() {
        OpenMeteoClient client = new OpenMeteoClient(baseUrl);

        OpenMeteoHourlyResponse response =
                client.getHourlyAirQuality(36.8065, 10.1815);

        assertNotNull(response);
        assertNotNull(response.getHourly());
        assertEquals(2, response.getHourly().getTime().size());
        assertEquals(55, response.getHourly().getUsAqi().get(1));
        assertEquals(12.5, response.getHourly().getPm25().get(1));
        assertEquals(20.0, response.getHourly().getPm10().get(1));
        assertEquals(1.5, response.getHourly().getUvIndex().get(1));
    }
}
