package tn.esprit.airqualityuvservice.repository;

import com.influxdb.client.InfluxDBClient;
import com.influxdb.client.InfluxDBClientFactory;
import org.junit.jupiter.api.Test;
import tn.esprit.airqualityuvservice.model.ReleveAirQualityUV;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import java.time.Instant;
import java.util.List;
import java.time.temporal.ChronoUnit;

class AirQualityRepositoryTest {

    @Test
    void testSave() {

        String token = System.getenv("INFLUXDB_TOKEN");

        try (InfluxDBClient client =
                     InfluxDBClientFactory.create(
                             "http://localhost:8088",
                             token.toCharArray(),
                             "skycast",
                             "air_quality_uv")) {

            AirQualityRepository repository =
                    new AirQualityRepository(client);

            ReleveAirQualityUV releve =
                    ReleveAirQualityUV.builder()
                            .villeId(999999L)
                            .timestamp(Instant.now())
                            .usAqi(45)
                            .pm25(12.5)
                            .pm10(20.3)
                            .uvIndex(3.2)
                            .source("TEST")
                            .build();

            repository.save(releve);

            System.out.println("Releve enregistre !");
        }
    }

    @Test
    void testFindLatest() {

        String token = System.getenv("INFLUXDB_TOKEN");

        assertNotNull(token, "Token InfluxDB manquant");

        try (InfluxDBClient client =
                     InfluxDBClientFactory.create(
                             "http://localhost:8088",
                             token.toCharArray(),
                             "skycast",
                             "air_quality_uv")) {

            AirQualityRepository repository =
                    new AirQualityRepository(client);

            Optional<ReleveAirQualityUV> resultat =
                    repository.findLatestByVilleId(999999L);

            assertTrue(resultat.isPresent());

            ReleveAirQualityUV releve = resultat.get();

            assertEquals(999999L, releve.getVilleId());
            assertEquals(45, releve.getUsAqi());

            System.out.println(releve);
        }
    }

    @Test
    void testFindHistory() {

        String token = System.getenv("INFLUXDB_TOKEN");

        assertNotNull(token, "Token InfluxDB manquant");

        try (InfluxDBClient client =
                     InfluxDBClientFactory.create(
                             "http://localhost:8088",
                             token.toCharArray(),
                             "skycast",
                             "air_quality_uv")) {

            AirQualityRepository repository =
                    new AirQualityRepository(client);

            Instant now = Instant.now();

            for (int i = 1; i <= 3; i++) {

                ReleveAirQualityUV releve =
                        ReleveAirQualityUV.builder()
                                .villeId(999998L)
                                .timestamp(now.minus(i, ChronoUnit.HOURS))
                                .usAqi(40 + i * 10)
                                .pm25(12.5)
                                .pm10(20.3)
                                .uvIndex(3.2)
                                .source("TEST")
                                .build();

                repository.save(releve);
            }

            List<ReleveAirQualityUV> historique =
                    repository.findHistoryByVilleId(999998L, 24);

            assertTrue(historique.size() >= 3);

            for (int i = 1; i < historique.size(); i++) {

                assertFalse(
                        historique.get(i).getTimestamp()
                                .isBefore(historique.get(i - 1).getTimestamp())
                );
            }

            for (ReleveAirQualityUV releve : historique) {

                assertEquals(999998L, releve.getVilleId());

                System.out.println(releve);
            }
        }

    }

    @Test
    void testUpdate() {

        String token = System.getenv("INFLUXDB_TOKEN");

        assertNotNull(token, "Token InfluxDB manquant");

        try (InfluxDBClient client =
                     InfluxDBClientFactory.create(
                             "http://localhost:8088",
                             token.toCharArray(),
                             "skycast",
                             "air_quality_uv")) {

            AirQualityRepository repository =
                    new AirQualityRepository(client);

            Instant timestamp = Instant.now();

            ReleveAirQualityUV releve =
                    ReleveAirQualityUV.builder()
                            .villeId(999997L)
                            .timestamp(timestamp)
                            .usAqi(45)
                            .pm25(12.5)
                            .pm10(20.3)
                            .uvIndex(3.2)
                            .source("TEST")
                            .build();

            repository.save(releve);

            // Modification des mesures
            releve.setUsAqi(65);
            releve.setPm25(18.2);
            releve.setPm10(25.6);

            repository.update(releve);

            ReleveAirQualityUV resultat =
                    repository.findLatestByVilleId(999997L)
                            .orElseThrow();

            assertEquals(65, resultat.getUsAqi());
            assertEquals(18.2, resultat.getPm25());
            assertEquals(25.6, resultat.getPm10());
            assertEquals(timestamp, resultat.getTimestamp());

            System.out.println(resultat);
        }
    }

    @Test
    void testDelete() {

        String token = System.getenv("INFLUXDB_TOKEN");

        assertNotNull(token, "Token InfluxDB manquant");

        try (InfluxDBClient client =
                     InfluxDBClientFactory.create(
                             "http://localhost:8088",
                             token.toCharArray(),
                             "skycast",
                             "air_quality_uv")) {

            AirQualityRepository repository =
                    new AirQualityRepository(client);

            Instant timestamp = Instant.now();

            ReleveAirQualityUV releve =
                    ReleveAirQualityUV.builder()
                            .villeId(999996L)
                            .timestamp(timestamp)
                            .usAqi(45)
                            .pm25(12.5)
                            .pm10(20.3)
                            .uvIndex(3.2)
                            .source("TEST")
                            .build();

            // 1. Enregistrer
            repository.save(releve);

            // 2. Vérifier son existence
            assertTrue(
                    repository.findHistoryByVilleId(999996L, 24)
                            .stream()
                            .anyMatch(r ->
                                    timestamp.equals(r.getTimestamp()))
            );

            // 3. Supprimer
            repository.delete(999996L, timestamp);

            // 4. Vérifier sa disparition
            assertFalse(
                    repository.findHistoryByVilleId(999996L, 24)
                            .stream()
                            .anyMatch(r ->
                                    timestamp.equals(r.getTimestamp()))
            );

            System.out.println("Releve supprime avec succes !");
        }
    }

    @Test
    void testCalculateAverageAqi() {

        String token = System.getenv("INFLUXDB_TOKEN");

        assertNotNull(token, "Token InfluxDB manquant");

        try (InfluxDBClient client =
                     InfluxDBClientFactory.create(
                             "http://localhost:8088",
                             token.toCharArray(),
                             "skycast",
                             "air_quality_uv")) {

            AirQualityRepository repository =
                    new AirQualityRepository(client);

            Instant now = Instant.now();

            int[] valeurs = {40, 60, 70, 50};

            for (int i = 0; i < valeurs.length; i++) {

                ReleveAirQualityUV releve =
                        ReleveAirQualityUV.builder()
                                .villeId(999995L)
                                .timestamp(now.minus(
                                        i + 1, ChronoUnit.HOURS))
                                .usAqi(valeurs[i])
                                .pm25(12.5)
                                .pm10(20.3)
                                .uvIndex(3.2)
                                .source("TEST")
                                .build();

                repository.save(releve);
            }

            Optional<Double> moyenne =
                    repository.calculateAverageAqi(999995L);

            assertTrue(moyenne.isPresent());

            assertEquals(55.0, moyenne.get(), 0.001);

            System.out.println("AQI moyen : " + moyenne.get());
        }
    }

    @Test
    void testFindByVilleIdAndTimestamp() {

        String token = System.getenv("INFLUXDB_TOKEN");

        assertNotNull(token, "Token InfluxDB manquant");

        try (InfluxDBClient client =
                     InfluxDBClientFactory.create(
                             "http://localhost:8088",
                             token.toCharArray(),
                             "skycast",
                             "air_quality_uv")) {

            AirQualityRepository repository =
                    new AirQualityRepository(client);

            Instant timestamp = Instant.now();

            ReleveAirQualityUV releve =
                    ReleveAirQualityUV.builder()
                            .villeId(999994L)
                            .timestamp(timestamp)
                            .usAqi(55)
                            .pm25(12.5)
                            .pm10(20.3)
                            .uvIndex(3.2)
                            .source("TEST")
                            .build();

            repository.save(releve);

            // Cas 1 : relevé existant
            Optional<ReleveAirQualityUV> resultat =
                    repository.findByVilleIdAndTimestamp(
                            999994L, timestamp);

            assertTrue(resultat.isPresent());
            assertEquals(55, resultat.get().getUsAqi());
            assertEquals(timestamp, resultat.get().getTimestamp());

            // Cas 2 : timestamp incorrect
            assertTrue(
                    repository.findByVilleIdAndTimestamp(
                                    999994L, timestamp.plusSeconds(10))
                            .isEmpty()
            );

            // Cas 3 : ville incorrecte
            assertTrue(
                    repository.findByVilleIdAndTimestamp(
                                    888888L, timestamp)
                            .isEmpty()
            );

            // Nettoyage du relevé de test
            repository.delete(999994L, timestamp);

            System.out.println("Les trois cas sont valides !");
        }
    }
}