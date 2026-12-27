package com.ms1.ms1.service;

import com.ms1.ms1.dto.CityAlertResponse;
import com.ms1.ms1.event.AlertCancelledEvent;
import com.ms1.ms1.event.AlertIssuedEvent;
import com.ms1.ms1.exception.CityNotFoundException;
import com.ms1.ms1.model.AlertStatus;
import com.ms1.ms1.model.City;
import com.ms1.ms1.model.CityAlert;
import com.ms1.ms1.repository.CityAlertRepository;
import com.ms1.ms1.repository.CityRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CityAlertServiceTest {

    private static final Instant T1 = Instant.parse("2026-12-26T10:00:00Z");
    private static final Instant T2 = Instant.parse("2026-12-26T12:00:00Z");

    private final CityAlertRepository alertRepository = mock(CityAlertRepository.class);
    private final CityRepository cityRepository = mock(CityRepository.class);
    private final CityAlertService service = new CityAlertService(alertRepository, cityRepository);

    private final City sfax = mock(City.class);

    @BeforeEach
    void setUp() {
        when(sfax.getId()).thenReturn(6L);
        when(sfax.getName()).thenReturn("Sfax");
        when(cityRepository.findById(6L)).thenReturn(Optional.of(sfax));
    }

    private static AlertIssuedEvent issued(Instant occurredAt) {
        return new AlertIssuedEvent(101L, 6L, "6", "Sfax",
                "HEATWAVE", "HIGH", "Canicule", "Temperatures > 40 C", occurredAt);
    }

    private static CityAlert activeAlert() {
        return new CityAlert(101L, 6L, "HEATWAVE", "HIGH", "Canicule",
                "Temperatures > 40 C", AlertStatus.ACTIVE, null, T1);
    }

    @Test
    void issuedEventStoresActiveAlertForCity() {
        when(alertRepository.findById(101L)).thenReturn(Optional.empty());

        service.onAlertIssued(issued(T1));

        var captor = ArgumentCaptor.forClass(CityAlert.class);
        verify(alertRepository).save(captor.capture());
        CityAlert saved = captor.getValue();
        assertThat(saved.getAlertId()).isEqualTo(101L);
        assertThat(saved.getCityId()).isEqualTo(6L);
        assertThat(saved.getAlertType()).isEqualTo("HEATWAVE");
        assertThat(saved.getSeverity()).isEqualTo("HIGH");
        assertThat(saved.getTitle()).isEqualTo("Canicule");
        assertThat(saved.getMessage()).isEqualTo("Temperatures > 40 C");
        assertThat(saved.getStatus()).isEqualTo(AlertStatus.ACTIVE);
        assertThat(saved.getOccurredAt()).isEqualTo(T1);
    }

    @Test
    void issuedEventAcceptsNumericVilleIdWhenCityIdIsMissing() {
        when(alertRepository.findById(101L)).thenReturn(Optional.empty());
        var event = new AlertIssuedEvent(101L, null, "6", null,
                "HEATWAVE", "HIGH", null, null, T1);

        service.onAlertIssued(event);

        verify(alertRepository).save(any(CityAlert.class));
    }

    @Test
    void issuedEventFallsBackToLegacySlugOnlyWhenNoNumericIdIsGiven() {
        when(alertRepository.findById(101L)).thenReturn(Optional.empty());
        when(cityRepository.findByVilleId("sfax")).thenReturn(Optional.of(sfax));
        var event = new AlertIssuedEvent(101L, null, "sfax", null,
                "HEATWAVE", "HIGH", null, null, T1);

        service.onAlertIssued(event);

        verify(cityRepository).findByVilleId("sfax");
        verify(alertRepository).save(any(CityAlert.class));
    }

    @Test
    void duplicateIssuedEventUpdatesTheSameRowByAlertId() {
        CityAlert existing = activeAlert();
        when(alertRepository.findById(101L)).thenReturn(Optional.of(existing));

        service.onAlertIssued(new AlertIssuedEvent(101L, 6L, "6", null,
                "FLOOD", "CRITICAL", "Inondation", "Pluie intense", T2));

        var captor = ArgumentCaptor.forClass(CityAlert.class);
        verify(alertRepository).save(captor.capture());
        assertThat(captor.getValue()).isSameAs(existing);
        assertThat(existing.getStatus()).isEqualTo(AlertStatus.ACTIVE);
        assertThat(existing.getAlertType()).isEqualTo("FLOOD");
        assertThat(existing.getSeverity()).isEqualTo("CRITICAL");
        assertThat(existing.getOccurredAt()).isEqualTo(T2);
    }

    @Test
    void reissuedAlertClearsPreviousCancellationReason() {
        CityAlert existing = activeAlert();
        existing.applyCancellation("levee", T1);
        when(alertRepository.findById(101L)).thenReturn(Optional.of(existing));

        service.onAlertIssued(issued(T2));

        assertThat(existing.getStatus()).isEqualTo(AlertStatus.ACTIVE);
        assertThat(existing.getReason()).isNull();
        verify(alertRepository).save(existing);
    }

    @Test
    void staleIssuedEventDoesNotOverwriteNewerState() {
        CityAlert existing = activeAlert();
        existing.applyCancellation("levee", T2);
        when(alertRepository.findById(101L)).thenReturn(Optional.of(existing));

        service.onAlertIssued(issued(T1.minusSeconds(60)));

        verify(alertRepository, never()).save(any());
        assertThat(existing.getStatus()).isEqualTo(AlertStatus.CANCELLED);
    }

    @Test
    void cancelledEventMarksExistingAlertCancelled() {
        CityAlert existing = activeAlert();
        when(alertRepository.findById(101L)).thenReturn(Optional.of(existing));

        service.onAlertCancelled(new AlertCancelledEvent(101L, 6L, "6", "levee", T2));

        verify(alertRepository).save(existing);
        assertThat(existing.getStatus()).isEqualTo(AlertStatus.CANCELLED);
        assertThat(existing.getReason()).isEqualTo("levee");
        assertThat(existing.getOccurredAt()).isEqualTo(T2);
        // Descriptive fields are kept for auditing/history.
        assertThat(existing.getAlertType()).isEqualTo("HEATWAVE");
        assertThat(existing.getTitle()).isEqualTo("Canicule");
    }

    @Test
    void duplicateCancelledEventIsIdempotent() {
        CityAlert existing = activeAlert();
        when(alertRepository.findById(101L)).thenReturn(Optional.of(existing));
        var event = new AlertCancelledEvent(101L, 6L, "6", "levee", T2);

        service.onAlertCancelled(event);
        service.onAlertCancelled(event);

        verify(alertRepository, org.mockito.Mockito.times(2)).save(existing);
        assertThat(existing.getStatus()).isEqualTo(AlertStatus.CANCELLED);
        assertThat(existing.getOccurredAt()).isEqualTo(T2);
    }

    @Test
    void cancellationWithoutPriorIssueStoresTombstoneThatBlocksOlderIssueReplay() {
        when(alertRepository.findById(101L)).thenReturn(Optional.empty());

        service.onAlertCancelled(new AlertCancelledEvent(101L, 6L, "6", "levee", T2));

        var captor = ArgumentCaptor.forClass(CityAlert.class);
        verify(alertRepository).save(captor.capture());
        CityAlert tombstone = captor.getValue();
        assertThat(tombstone.getAlertId()).isEqualTo(101L);
        assertThat(tombstone.getCityId()).isEqualTo(6L);
        assertThat(tombstone.getStatus()).isEqualTo(AlertStatus.CANCELLED);
        assertThat(tombstone.getReason()).isEqualTo("levee");

        clearInvocations(alertRepository);
        when(alertRepository.findById(101L)).thenReturn(Optional.of(tombstone));

        service.onAlertIssued(issued(T1));

        verify(alertRepository, never()).save(any());
        assertThat(tombstone.getStatus()).isEqualTo(AlertStatus.CANCELLED);
    }

    @Test
    void staleCancelledEventIsIgnored() {
        CityAlert existing = activeAlert();
        when(alertRepository.findById(101L)).thenReturn(Optional.of(existing));

        service.onAlertCancelled(new AlertCancelledEvent(101L, 6L, "6", "late", T1.minusSeconds(60)));

        verify(alertRepository, never()).save(any());
        assertThat(existing.getStatus()).isEqualTo(AlertStatus.ACTIVE);
    }

    @Test
    void invalidIssuedEventsAreRejected() {
        assertThatThrownBy(() -> service.onAlertIssued(null))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> service.onAlertIssued(new AlertIssuedEvent(
                null, 6L, "6", null, "HEATWAVE", "HIGH", null, null, T1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("alertId");

        assertThatThrownBy(() -> service.onAlertIssued(new AlertIssuedEvent(
                101L, 6L, "6", null, "HEATWAVE", "HIGH", null, null, null)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("occurredAt");

        assertThatThrownBy(() -> service.onAlertIssued(new AlertIssuedEvent(
                101L, 6L, "6", null, " ", "HIGH", null, null, T1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("alertType");

        assertThatThrownBy(() -> service.onAlertIssued(new AlertIssuedEvent(
                101L, 6L, "6", null, "HEATWAVE", null, null, null, T1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("severity");

        assertThatThrownBy(() -> service.onAlertIssued(new AlertIssuedEvent(
                101L, null, " ", null, "HEATWAVE", "HIGH", null, null, T1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cityId or villeId");

        assertThatThrownBy(() -> service.onAlertIssued(new AlertIssuedEvent(
                101L, 6L, "7", null, "HEATWAVE", "HIGH", null, null, T1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("disagree");
    }

    @Test
    void sameAlertIdCannotBeReassignedToAnotherCity() {
        CityAlert existing = activeAlert();
        City tunis = mock(City.class);
        when(tunis.getId()).thenReturn(7L);
        when(alertRepository.findById(101L)).thenReturn(Optional.of(existing));
        when(cityRepository.findById(7L)).thenReturn(Optional.of(tunis));

        assertThatThrownBy(() -> service.onAlertIssued(new AlertIssuedEvent(
                101L, 7L, "7", null, "FLOOD", "HIGH", null, null, T2)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("belongs to city 6");
        verify(alertRepository, never()).save(any());
    }

    @Test
    void unknownCityRejectsEvent() {
        when(cityRepository.findById(999L)).thenReturn(Optional.empty());
        when(alertRepository.findById(101L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.onAlertIssued(new AlertIssuedEvent(
                101L, 999L, "999", null, "HEATWAVE", "HIGH", null, null, T1)))
                .isInstanceOf(CityNotFoundException.class);
        verify(alertRepository, never()).save(any());
    }

    @Test
    void invalidCancelledEventsAreRejected() {
        assertThatThrownBy(() -> service.onAlertCancelled(null))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> service.onAlertCancelled(new AlertCancelledEvent(
                null, 6L, "6", null, T1)))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> service.onAlertCancelled(new AlertCancelledEvent(
                101L, 6L, "6", null, null)))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> service.onAlertCancelled(new AlertCancelledEvent(
                101L, null, null, null, T1)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void activeForCityMapsStoredAlertsWithCatalogueCityName() {
        CityAlert alert = activeAlert();
        when(alertRepository.findByCityIdAndStatusOrderByOccurredAtDesc(6L, AlertStatus.ACTIVE))
                .thenReturn(List.of(alert));

        List<CityAlertResponse> result = service.activeForCity(6L);

        assertThat(result).hasSize(1);
        CityAlertResponse response = result.get(0);
        assertThat(response.alertId()).isEqualTo(101L);
        assertThat(response.cityId()).isEqualTo(6L);
        assertThat(response.villeId()).isEqualTo("6");
        assertThat(response.cityName()).isEqualTo("Sfax");
        assertThat(response.alertType()).isEqualTo("HEATWAVE");
        assertThat(response.severity()).isEqualTo("HIGH");
        assertThat(response.title()).isEqualTo("Canicule");
        assertThat(response.message()).isEqualTo("Temperatures > 40 C");
        assertThat(response.occurredAt()).isEqualTo(T1);
        assertThat(response.status()).isEqualTo("ACTIVE");
    }

    @Test
    void activeForCityRejectsNullId() {
        assertThatThrownBy(() -> service.activeForCity(null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void activeForUnknownCityThrowsCityNotFound() {
        when(cityRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.activeForCity(999L))
                .isInstanceOf(CityNotFoundException.class);
    }
}
