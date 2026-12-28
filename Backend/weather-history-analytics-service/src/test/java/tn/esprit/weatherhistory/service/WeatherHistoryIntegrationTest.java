package tn.esprit.weatherhistory.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import tn.esprit.weatherhistory.consumer.LocationEventConsumer;
import tn.esprit.weatherhistory.dto.ObservationRequest;
import tn.esprit.weatherhistory.dto.ObservationResponse;
import tn.esprit.weatherhistory.entity.ObservationMeteo;
import tn.esprit.weatherhistory.event.LocationDeletedEvent;
import tn.esprit.weatherhistory.exception.ResourceNotFoundException;
import tn.esprit.weatherhistory.repository.ObservationMeteoRepository;

import java.time.Instant;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
class WeatherHistoryIntegrationTest {

    @Autowired
    private ObservationService observationService;

    @Autowired
    private LocationEventConsumer locationEventConsumer;

    @Autowired
    private ObservationMeteoRepository observationRepository;

    @BeforeEach
    void nettoyerLaBase() {
        observationRepository.deleteAll();
    }

    @Test
    void crudEtRechercheDesObservations() {
        ObservationResponse creee = observationService.create(request("6", "Sfax", LocalDate.of(2024, 12, 25), 8.5, 18.2));
        assertEquals("Sfax", creee.villeNom());
        assertEquals(13.35, creee.tempMoy());

        assertEquals(1, observationService.getAll("6", LocalDate.of(2024, 12, 1),
                LocalDate.of(2024, 12, 31), 0, 20).getTotalElements());

        observationService.update(creee.id(), request("6", "Sfax", LocalDate.of(2024, 12, 25), 9.0, 19.0));
        assertEquals(9.0, observationService.getById(creee.id()).tempMin());

        observationService.delete(creee.id());
        assertThrows(ResourceNotFoundException.class, () -> observationService.getById(creee.id()));
    }

    @Test
    void rechercheAvecFiltresOptionnels() {
        observationService.create(request("6", "Sfax", LocalDate.of(2024, 12, 25), 8.5, 18.2));

        assertEquals(1, observationService.getAll(null, null, null, 0, 20).getTotalElements());
        assertEquals(1, observationService.getAll("6", null, null, 0, 20).getTotalElements());
        assertEquals(0, observationService.getAll("7", null, null, 0, 20).getTotalElements());
        assertEquals(1, observationService.getAll(null,
                LocalDate.of(2024, 12, 1), LocalDate.of(2024, 12, 31), 0, 20).getTotalElements());
        assertEquals(0, observationService.getAll(null,
                LocalDate.of(2025, 1, 1), LocalDate.of(2025, 1, 31), 0, 20).getTotalElements());
    }

    @Test
    void locationDeletedSupprimeLesObservationsDeLaVille() {
        observationService.create(request("6", "Sfax", LocalDate.of(2024, 12, 25), 8.5, 18.2));
        observationService.create(request("6", "Sfax", LocalDate.of(2024, 12, 26), 9.0, 19.0));
        observationService.create(request("7", "Sousse", LocalDate.of(2024, 12, 25), 10.0, 20.0));

        locationEventConsumer.handleLocationDeleted(
                new LocationDeletedEvent(6L, "6", "Sfax", Instant.now()));

        assertTrue(observationRepository.findByVilleIdAndDateObservationBetweenOrderByDateObservationAsc(
                "6", LocalDate.of(2024, 1, 1), LocalDate.of(2024, 12, 31)).isEmpty());
        assertEquals(1, observationRepository.countByVilleIdAndDateObservationBetween(
                "7", LocalDate.of(2024, 1, 1), LocalDate.of(2024, 12, 31)));
    }

    @Test
    void locationDeletedUtiliseCityIdSiVilleIdAbsent() {
        observationService.create(request("12", "Bizerte", LocalDate.of(2024, 12, 25), 8.0, 17.0));

        locationEventConsumer.handleLocationDeleted(
                new LocationDeletedEvent(12L, null, "Bizerte", Instant.now()));

        assertTrue(observationRepository.findAll().isEmpty());
    }

    @Test
    void statistiquesEtSeriesTemporelles() {
        observationService.create(request("6", "Sfax", LocalDate.of(2024, 12, 25), 8.5, 18.2));
        observationService.create(request("6", "Sfax", LocalDate.of(2024, 12, 26), 9.5, 19.5));

        assertEquals(2, observationService.getTemperatures("6",
                LocalDate.of(2024, 12, 1), LocalDate.of(2024, 12, 31)).serie().size());
        assertEquals(1.0, observationService.getPluie("6",
                LocalDate.of(2024, 12, 1), LocalDate.of(2024, 12, 31)).cumulTotalMm());
        assertEquals(25.3, observationService.getVent("6",
                LocalDate.of(2024, 12, 1), LocalDate.of(2024, 12, 31)).ventMaxAbsolu());
    }

    private static ObservationRequest request(String villeId, String villeNom, LocalDate date,
                                              double tempMin, double tempMax) {
        return new ObservationRequest(
                villeId,
                villeNom,
                date,
                tempMin,
                tempMax,
                (tempMin + tempMax) / 2,
                0.5,
                25.3,
                65.0,
                ObservationMeteo.SourceDonnees.MANUEL
        );
    }
}
