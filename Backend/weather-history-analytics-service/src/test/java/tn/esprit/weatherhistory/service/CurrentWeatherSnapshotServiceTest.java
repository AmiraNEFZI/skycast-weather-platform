package tn.esprit.weatherhistory.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tn.esprit.weatherhistory.client.ForecastClient;
import tn.esprit.weatherhistory.client.dto.CurrentWeatherDto;
import tn.esprit.weatherhistory.dto.ObservationResponse;
import tn.esprit.weatherhistory.entity.ObservationMeteo;
import tn.esprit.weatherhistory.entity.ObservationMeteo.SourceDonnees;
import tn.esprit.weatherhistory.exception.ConflitException;
import tn.esprit.weatherhistory.exception.ServiceIndisponibleException;
import tn.esprit.weatherhistory.repository.ObservationMeteoRepository;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CurrentWeatherSnapshotServiceTest {

    private ObservationMeteoRepository repository;
    private ForecastClient forecastClient;
    private CurrentWeatherSnapshotService service;

    @BeforeEach
    void setUp() {
        repository = mock(ObservationMeteoRepository.class);
        forecastClient = mock(ForecastClient.class);
        service = new CurrentWeatherSnapshotService(repository, forecastClient);
        when(repository.save(any(ObservationMeteo.class))).thenAnswer(invocation -> {
            ObservationMeteo entity = invocation.getArgument(0);
            if (entity.getId() == null) {
                entity.setId(1L);
            }
            return entity;
        });
    }

    @Test
    void creeUneObservationMs3PourLaDateDeLaMesure() {
        Instant mesure = Instant.parse("2026-07-15T10:00:00Z");
        when(forecastClient.getCurrentWeather("6")).thenReturn(new CurrentWeatherDto(
                "6", "Sfax", 31.5, 55, 18.0, 1, "Dégagé", mesure, mesure));
        when(repository.findByVilleIdAndDateObservation("6", LocalDate.of(2026, 7, 15)))
                .thenReturn(Optional.empty());

        ObservationResponse response = service.synchroniserJourCourant("6");

        assertEquals("6", response.villeId());
        assertEquals("Sfax", response.villeNom());
        assertEquals(LocalDate.of(2026, 7, 15), response.dateObservation());
        assertEquals(31.5, response.tempMin());
        assertEquals(31.5, response.tempMax());
        assertEquals(31.5, response.tempMoy());
        assertEquals(18.0, response.ventMaxKmh());
        assertEquals(55.0, response.humiditePct());
        assertEquals(SourceDonnees.MS3, response.source());
    }

    @Test
    void cumuleMinMaxVentSurUneObservationMs3Existante() {
        LocalDate date = LocalDate.of(2026, 7, 15);
        ObservationMeteo existante = new ObservationMeteo();
        existante.setId(9L);
        existante.setVilleId("6");
        existante.setVilleNom("Sfax");
        existante.setDateObservation(date);
        existante.setTempMin(28.0);
        existante.setTempMax(33.0);
        existante.setTempMoy(30.5);
        existante.setVentMaxKmh(22.0);
        existante.setHumiditePct(60.0);
        existante.setSource(SourceDonnees.MS3);

        when(repository.findByVilleIdAndDateObservation("6", date)).thenReturn(Optional.of(existante));
        when(forecastClient.getCurrentWeather("6")).thenReturn(new CurrentWeatherDto(
                "6", "Sfax", 36.2, 48, 15.0, 0, "Ensoleillé",
                Instant.parse("2026-07-15T14:00:00Z"), null));

        ObservationResponse response = service.synchroniserJourCourant("6");

        assertEquals(9L, response.id());
        assertEquals(28.0, response.tempMin());
        assertEquals(36.2, response.tempMax());
        assertEquals(32.1, response.tempMoy());
        assertEquals(22.0, response.ventMaxKmh());
        assertEquals(48.0, response.humiditePct());
        assertEquals(SourceDonnees.MS3, response.source());
    }

    @Test
    void refuseDEcraserUneObservationManuelleOuImportee() {
        LocalDate date = LocalDate.of(2026, 7, 15);
        ObservationMeteo manuelle = new ObservationMeteo();
        manuelle.setId(4L);
        manuelle.setVilleId("6");
        manuelle.setDateObservation(date);
        manuelle.setSource(SourceDonnees.MANUEL);

        when(repository.findByVilleIdAndDateObservation("6", date)).thenReturn(Optional.of(manuelle));
        when(forecastClient.getCurrentWeather("6")).thenReturn(new CurrentWeatherDto(
                "6", "Sfax", 30.0, 50, 10.0, 0, "Ensoleillé", Instant.parse("2026-07-15T12:00:00Z"), null));

        assertThrows(ConflitException.class, () -> service.synchroniserJourCourant("6"));
        verify(repository, never()).save(any());
    }

    @Test
    void signaleUneTemperatureMs3Manquante() {
        when(forecastClient.getCurrentWeather("6")).thenReturn(new CurrentWeatherDto(
                "6", "Sfax", null, 50, 10.0, 0, "Inconnu",
                Instant.now(), null));

        assertThrows(ServiceIndisponibleException.class, () -> service.synchroniserJourCourant("6"));
        verify(repository, never()).save(any());
    }

    @Test
    void utiliseLaDateDuJourSiLaMesureNAPasDeTimestamp() {
        when(forecastClient.getCurrentWeather("6")).thenReturn(new CurrentWeatherDto(
                "6", "Sfax", 25.0, 50, 10.0, 0, "Dégagé", null, null));
        LocalDate aujourdHui = LocalDate.now(ZoneOffset.UTC);
        when(repository.findByVilleIdAndDateObservation("6", aujourdHui))
                .thenReturn(Optional.empty());

        ArgumentCaptor<ObservationMeteo> captor = ArgumentCaptor.forClass(ObservationMeteo.class);
        service.synchroniserJourCourant("6");

        verify(repository).save(captor.capture());
        assertEquals(aujourdHui, captor.getValue().getDateObservation());
        assertEquals(SourceDonnees.MS3, captor.getValue().getSource());
    }
}
