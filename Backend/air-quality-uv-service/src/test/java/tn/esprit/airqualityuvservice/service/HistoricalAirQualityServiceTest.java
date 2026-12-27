package tn.esprit.airqualityuvservice.service;

import com.influxdb.client.InfluxDBClient;
import com.influxdb.client.InfluxDBClientFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import tn.esprit.airqualityuvservice.client.OpenMeteoClient;
import tn.esprit.airqualityuvservice.mapper.HistoricalAirQualityMapper;
import tn.esprit.airqualityuvservice.model.ReleveAirQualityUV;
import tn.esprit.airqualityuvservice.repository.AirQualityRepository;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "MS6_INTEGRATION_TESTS", matches = "true")
class HistoricalAirQualityServiceTest {

    @Test
    void importeEtRelitHistorique() {

        String token = System.getenv("INFLUXDB_TOKEN");
        assertNotNull(token, "Token InfluxDB manquant");

        try (InfluxDBClient client = InfluxDBClientFactory.create(
                "http://localhost:8088",
                token.toCharArray(),
                "skycast",
                "air_quality_uv")) {

            AirQualityRepository repository =
                    new AirQualityRepository(client);

            OpenMeteoClient openMeteoClient = new OpenMeteoClient(
                    "https://air-quality-api.open-meteo.com/v1/air-quality"
            );

            HistoricalAirQualityMapper mapper =
                    new HistoricalAirQualityMapper();

            HistoricalAirQualityService service =
                    new HistoricalAirQualityService(
                            openMeteoClient,
                            mapper,
                            repository
                    );

            // ID fictif, avec les coordonnées de Tunis.
            Long villeTest = 999988L;

            int nombreTraite = service.importerHistorique(
                    villeTest,
                    36.8065,
                    10.1815
            );

            List<ReleveAirQualityUV> historique =
                    repository.findImportedHistoryByVilleId(villeTest, 168);

            assertTrue(nombreTraite > 0, "Aucun relevé reçu d'Open-Meteo");
            assertFalse(historique.isEmpty(), "Aucun relevé relu depuis InfluxDB");

            System.out.println("Relevés traités : " + nombreTraite);
            System.out.println("Relevés retrouvés : " + historique.size());
        }
    }
}