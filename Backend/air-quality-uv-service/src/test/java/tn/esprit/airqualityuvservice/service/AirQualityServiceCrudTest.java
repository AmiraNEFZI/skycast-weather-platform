package tn.esprit.airqualityuvservice.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.airqualityuvservice.client.LocationClient;
import tn.esprit.airqualityuvservice.client.OpenMeteoClient;
import tn.esprit.airqualityuvservice.mapper.AirQualityMapper;
import tn.esprit.airqualityuvservice.messaging.AirQualityPublisher;
import tn.esprit.airqualityuvservice.model.ReleveAirQualityUV;
import tn.esprit.airqualityuvservice.repository.AirQualityRepository;
import tn.esprit.airqualityuvservice.dto.ReleveRequest;
import com.influxdb.client.InfluxDBClient;
import com.influxdb.client.InfluxDBClientFactory;
import static org.junit.jupiter.api.Assertions.*;
import java.time.Instant;
import java.util.Optional;
import org.springframework.web.client.RestClientException;
import tn.esprit.airqualityuvservice.client.dto.VilleDto;

import java.util.List;
import java.util.Set;

import static org.mockito.Mockito.*;

class AirQualityServiceCrudTest {

    @Test
    void supprimeUnReleveUniquementImporte() {

        AirQualityRepository repository = mock(AirQualityRepository.class);

        AirQualityService service = new AirQualityService(
                repository,
                mock(OpenMeteoClient.class),
                mock(AirQualityMapper.class),
                mock(LocationClient.class),
                mock(AirQualityPublisher.class),
                mock(AirQualityHistoryMerger.class),
                mock(HistoricalAirQualityService.class)
        );

        Long villeId = 1L;
        Instant timestamp = Instant.parse("2026-12-27T10:00:00Z");

        ReleveAirQualityUV importe = ReleveAirQualityUV.builder()
                .villeId(villeId)
                .timestamp(timestamp)
                .usAqi(42)
                .source("OPEN_METEO")
                .build();

        when(repository.isDeleted(villeId, timestamp))
                .thenReturn(false);

        when(repository.findByVilleIdAndTimestamp(villeId, timestamp))
                .thenReturn(Optional.empty());

        when(repository.findImportedByVilleIdAndTimestamp(villeId, timestamp))
                .thenReturn(Optional.of(importe));

        service.deleteReleve(villeId, timestamp);

        // Une trace doit être créée.
        verify(repository).markAsDeleted(villeId, timestamp);

        // Aucun point principal n'existe : inutile de le supprimer.
        verify(repository, never()).delete(villeId, timestamp);
    }
    @Test
    void corrigeUnReleveImporte() {

        AirQualityRepository repository = mock(AirQualityRepository.class);

        AirQualityService service = new AirQualityService(
                repository,
                mock(OpenMeteoClient.class),
                mock(AirQualityMapper.class),
                mock(LocationClient.class),
                mock(AirQualityPublisher.class),
                mock(AirQualityHistoryMerger.class),
                mock(HistoricalAirQualityService.class)
        );

        Long villeId = 1L;
        Instant timestamp = Instant.parse("2026-12-27T10:00:00Z");

        ReleveAirQualityUV importe = ReleveAirQualityUV.builder()
                .villeId(villeId)
                .timestamp(timestamp)
                .usAqi(42)
                .source("OPEN_METEO")
                .build();

        ReleveRequest request = new ReleveRequest();
        request.setVilleId(villeId);
        request.setTimestamp(timestamp);
        request.setUsAqi(55);
        request.setPm25(12.0);
        request.setPm10(20.0);
        request.setUvIndex(1.5);

        when(repository.isDeleted(villeId, timestamp))
                .thenReturn(false);

        when(repository.findByVilleIdAndTimestamp(villeId, timestamp))
                .thenReturn(Optional.empty());

        when(repository.findImportedByVilleIdAndTimestamp(villeId, timestamp))
                .thenReturn(Optional.of(importe));

        ReleveAirQualityUV resultat =
                service.updateReleve(villeId, timestamp, request);

        assertEquals(55, resultat.getUsAqi());
        assertEquals("MANUAL", resultat.getSource());

        verify(repository).update(resultat);
    }

    @Test
    void recreeUnReleveSupprime() {

        AirQualityRepository repository = mock(AirQualityRepository.class);

        AirQualityService service = new AirQualityService(
                repository,
                mock(OpenMeteoClient.class),
                mock(AirQualityMapper.class),
                mock(LocationClient.class),
                mock(AirQualityPublisher.class),
                mock(AirQualityHistoryMerger.class),
                mock(HistoricalAirQualityService.class)
        );

        Long villeId = 1L;
        Instant timestamp = Instant.now().minusSeconds(3600);

        ReleveRequest request = new ReleveRequest();
        request.setVilleId(villeId);
        request.setTimestamp(timestamp);
        request.setUsAqi(55);
        request.setPm25(12.0);
        request.setPm10(20.0);
        request.setUvIndex(1.5);

        when(repository.isDeleted(villeId, timestamp))
                .thenReturn(true);

        when(repository.findByVilleIdAndTimestamp(villeId, timestamp))
                .thenReturn(Optional.empty());

        when(repository.findImportedByVilleIdAndTimestamp(villeId, timestamp))
                .thenReturn(Optional.empty());

        ReleveAirQualityUV resultat = service.createReleve(request);

        assertEquals("MANUAL", resultat.getSource());

        verify(repository).save(resultat);
        verify(repository).markAsRestored(villeId, timestamp);
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "MS6_INTEGRATION_TESTS", matches = "true")
    void cycleCrudAvecInfluxDB() {

        String token = System.getenv("INFLUXDB_TOKEN");
        assertNotNull(token, "Token InfluxDB manquant");

        try (InfluxDBClient client = InfluxDBClientFactory.create(
                "http://localhost:8088",
                token.toCharArray(),
                "skycast",
                "air_quality_uv")) {

            AirQualityRepository repository = new AirQualityRepository(client);

            AirQualityService service = new AirQualityService(
                    repository,
                    mock(OpenMeteoClient.class),
                    mock(AirQualityMapper.class),
                    mock(LocationClient.class),
                    mock(AirQualityPublisher.class),
                    mock(AirQualityHistoryMerger.class),
                    mock(HistoricalAirQualityService.class)
            );

            Long villeTest = 999984L;
            Instant timestamp = Instant.now().minusSeconds(3600);

            ReleveAirQualityUV importe = ReleveAirQualityUV.builder()
                    .villeId(villeTest)
                    .timestamp(timestamp)
                    .usAqi(42)
                    .pm25(10.0)
                    .pm10(18.0)
                    .uvIndex(1.0)
                    .source("OPEN_METEO")
                    .build();

            repository.saveHistorical(importe);

            ReleveRequest request = new ReleveRequest();
            request.setVilleId(villeTest);
            request.setTimestamp(timestamp);
            request.setUsAqi(55);
            request.setPm25(12.0);
            request.setPm10(20.0);
            request.setUvIndex(1.5);

            // 1. Corriger le relevé importé.
            service.updateReleve(villeTest, timestamp, request);

            ReleveAirQualityUV correction = repository
                    .findByVilleIdAndTimestamp(villeTest, timestamp)
                    .orElseThrow();

            assertEquals(55, correction.getUsAqi());
            assertEquals("MANUAL", correction.getSource());

            // 2. Le supprimer.
            service.deleteReleve(villeTest, timestamp);

            assertTrue(repository.isDeleted(villeTest, timestamp));
            assertTrue(repository
                    .findByVilleIdAndTimestamp(villeTest, timestamp)
                    .isEmpty());

            // 3. Le recréer.
            service.createReleve(request);

            assertFalse(repository.isDeleted(villeTest, timestamp));

            ReleveAirQualityUV recree = repository
                    .findByVilleIdAndTimestamp(villeTest, timestamp)
                    .orElseThrow();

            assertEquals(55, recree.getUsAqi());
            assertEquals("MANUAL", recree.getSource());
        }
    }

    @Test
    void retourneHistoriqueLocalSiOpenMeteoEstIndisponible() {

        AirQualityRepository repository = mock(AirQualityRepository.class);
        LocationClient locationClient = mock(LocationClient.class);
        HistoricalAirQualityService historicalService =
                mock(HistoricalAirQualityService.class);

        AirQualityService service = new AirQualityService(
                repository,
                mock(OpenMeteoClient.class),
                mock(AirQualityMapper.class),
                locationClient,
                mock(AirQualityPublisher.class),
                new AirQualityHistoryMerger(),
                historicalService
        );

        Long villeId = 1L;

        ReleveAirQualityUV releveLocal = ReleveAirQualityUV.builder()
                .villeId(villeId)
                .timestamp(Instant.now().minusSeconds(3600))
                .usAqi(45)
                .source("OPEN_METEO")
                .build();

        // Aucun import récent : MS6 va tenter un nouvel import.
        when(repository.hasRecentHistoryImport(villeId))
                .thenReturn(false);

        // MS1 répond correctement.
        when(locationClient.findById(villeId))
                .thenReturn(new VilleDto(
                        villeId, "Tunis", 36.8065, 10.1815
                ));

        // Open-Meteo est indisponible.
        when(historicalService.importerHistorique(
                villeId, 36.8065, 10.1815
        )).thenThrow(new RestClientException("Open-Meteo indisponible"));

        // Un relevé est déjà disponible localement.
        when(repository.findHistoryByVilleId(villeId, 24))
                .thenReturn(List.of(releveLocal));

        when(repository.findImportedHistoryByVilleId(villeId, 24))
                .thenReturn(List.of());

        when(repository.findDeletedTimestamps(villeId, 24))
                .thenReturn(Set.of());

        List<ReleveAirQualityUV> resultat = service.getHistory(villeId, 24);

        assertEquals(1, resultat.size());
        assertEquals(45, resultat.get(0).getUsAqi());
    }

    @Test
    void retourne503SiOpenMeteoEstIndisponibleEtAucunHistoriqueLocal() {

        AirQualityRepository repository = mock(AirQualityRepository.class);
        LocationClient locationClient = mock(LocationClient.class);
        HistoricalAirQualityService historicalService =
                mock(HistoricalAirQualityService.class);

        AirQualityService service = new AirQualityService(
                repository,
                mock(OpenMeteoClient.class),
                mock(AirQualityMapper.class),
                locationClient,
                mock(AirQualityPublisher.class),
                new AirQualityHistoryMerger(),
                historicalService
        );

        Long villeId = 1L;

        when(repository.hasRecentHistoryImport(villeId))
                .thenReturn(false);

        when(locationClient.findById(villeId))
                .thenReturn(new VilleDto(
                        villeId, "Tunis", 36.8065, 10.1815
                ));

        when(historicalService.importerHistorique(
                villeId, 36.8065, 10.1815
        )).thenThrow(new RestClientException("Open-Meteo indisponible"));

        when(repository.findHistoryByVilleId(villeId, 24))
                .thenReturn(List.of());

        when(repository.findImportedHistoryByVilleId(villeId, 24))
                .thenReturn(List.of());

        when(repository.findDeletedTimestamps(villeId, 24))
                .thenReturn(Set.of());

        ResponseStatusException erreur = assertThrows(
                ResponseStatusException.class,
                () -> service.getHistory(villeId, 24)
        );

        assertEquals(503, erreur.getStatusCode().value());
    }
}