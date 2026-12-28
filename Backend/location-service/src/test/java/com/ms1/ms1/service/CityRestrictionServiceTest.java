package com.ms1.ms1.service;

import com.ms1.ms1.dto.CityRestrictionResponse;
import com.ms1.ms1.event.RestrictionDeletedEvent;
import com.ms1.ms1.event.RestrictionPublishedEvent;
import com.ms1.ms1.exception.CityNotFoundException;
import com.ms1.ms1.model.City;
import com.ms1.ms1.model.CityRestriction;
import com.ms1.ms1.repository.CityRepository;
import com.ms1.ms1.repository.CityRestrictionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.time.LocalDate;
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

class CityRestrictionServiceTest {

    private static final Instant T1 = Instant.parse("2026-12-26T10:00:00Z");
    private static final Instant T2 = Instant.parse("2026-12-26T12:00:00Z");
    private static final LocalDate D1 = LocalDate.of(2026, 12, 27);
    private static final LocalDate D2 = LocalDate.of(2026, 12, 31);

    private final CityRestrictionRepository restrictionRepository = mock(CityRestrictionRepository.class);
    private final CityRepository cityRepository = mock(CityRepository.class);
    private final CityRestrictionService service =
            new CityRestrictionService(restrictionRepository, cityRepository);

    private final City sfax = mock(City.class);

    @BeforeEach
    void setUp() {
        when(sfax.getId()).thenReturn(6L);
        when(sfax.getName()).thenReturn("Sfax");
        when(cityRepository.findById(6L)).thenReturn(Optional.of(sfax));
    }

    private static RestrictionPublishedEvent published(Instant occurredAt) {
        return new RestrictionPublishedEvent(42L, "6", "Sfax", D1, D2,
                "Sécheresse", List.of("user1"), occurredAt);
    }

    private static CityRestriction stored() {
        return new CityRestriction(42L, 6L, D1, D2, "Sécheresse", false, T1);
    }

    @Test
    void publishedEventStoresRestrictionForCity() {
        when(restrictionRepository.findById(42L)).thenReturn(Optional.empty());

        service.onRestrictionPublished(published(T1));

        var captor = ArgumentCaptor.forClass(CityRestriction.class);
        verify(restrictionRepository).save(captor.capture());
        CityRestriction saved = captor.getValue();
        assertThat(saved.getRestrictionId()).isEqualTo(42L);
        assertThat(saved.getCityId()).isEqualTo(6L);
        assertThat(saved.getDateDebut()).isEqualTo(D1);
        assertThat(saved.getDateFin()).isEqualTo(D2);
        assertThat(saved.getMotif()).isEqualTo("Sécheresse");
        assertThat(saved.isDeleted()).isFalse();
        assertThat(saved.getOccurredAt()).isEqualTo(T1);
    }

    @Test
    void publishedEventFallsBackToLegacySlug() {
        when(restrictionRepository.findById(42L)).thenReturn(Optional.empty());
        when(cityRepository.findByVilleId("sfax")).thenReturn(Optional.of(sfax));
        var event = new RestrictionPublishedEvent(42L, "sfax", "Sfax", D1, D2,
                "Sécheresse", List.of(), T1);

        service.onRestrictionPublished(event);

        verify(cityRepository).findByVilleId("sfax");
        verify(restrictionRepository).save(any(CityRestriction.class));
    }

    @Test
    void updateEventRefreshesTheSameRowByRestrictionId() {
        CityRestriction existing = stored();
        when(restrictionRepository.findById(42L)).thenReturn(Optional.of(existing));
        LocalDate newEnd = LocalDate.of(2027, 1, 5);

        service.onRestrictionPublished(new RestrictionPublishedEvent(
                42L, "6", "Sfax", D1, newEnd, "Nouveau motif", null, T2));

        var captor = ArgumentCaptor.forClass(CityRestriction.class);
        verify(restrictionRepository).save(captor.capture());
        assertThat(captor.getValue()).isSameAs(existing);
        assertThat(existing.getDateFin()).isEqualTo(newEnd);
        assertThat(existing.getMotif()).isEqualTo("Nouveau motif");
        assertThat(existing.getOccurredAt()).isEqualTo(T2);
    }

    @Test
    void staleEventDoesNotOverwriteNewerState() {
        CityRestriction existing = stored();
        existing.applyDetails(D1, D2, "Récent", T2);
        when(restrictionRepository.findById(42L)).thenReturn(Optional.of(existing));

        service.onRestrictionPublished(published(T1));

        verify(restrictionRepository, never()).save(any());
        assertThat(existing.getMotif()).isEqualTo("Récent");
    }

    @Test
    void deletionMarksExistingRestrictionDeleted() {
        CityRestriction existing = stored();
        when(restrictionRepository.findById(42L)).thenReturn(Optional.of(existing));

        service.onRestrictionDeleted(new RestrictionDeletedEvent(42L, "6", T2));

        verify(restrictionRepository).save(existing);
        assertThat(existing.isDeleted()).isTrue();
        assertThat(existing.getOccurredAt()).isEqualTo(T2);
    }

    @Test
    void deletionWithoutPriorCreationStoresTombstoneThatBlocksOlderReplay() {
        when(restrictionRepository.findById(42L)).thenReturn(Optional.empty());

        service.onRestrictionDeleted(new RestrictionDeletedEvent(42L, "6", T2));

        var captor = ArgumentCaptor.forClass(CityRestriction.class);
        verify(restrictionRepository).save(captor.capture());
        CityRestriction tombstone = captor.getValue();
        assertThat(tombstone.getRestrictionId()).isEqualTo(42L);
        assertThat(tombstone.getCityId()).isEqualTo(6L);
        assertThat(tombstone.isDeleted()).isTrue();
        assertThat(tombstone.getOccurredAt()).isEqualTo(T2);

        clearInvocations(restrictionRepository);
        when(restrictionRepository.findById(42L)).thenReturn(Optional.of(tombstone));

        service.onRestrictionPublished(published(T1));

        verify(restrictionRepository, never()).save(any());
        assertThat(tombstone.isDeleted()).isTrue();
    }

    @Test
    void staleDeletionIsIgnored() {
        CityRestriction existing = stored();
        existing.applyDetails(D1, D2, "Récent", T2);
        when(restrictionRepository.findById(42L)).thenReturn(Optional.of(existing));

        service.onRestrictionDeleted(new RestrictionDeletedEvent(42L, "6", T1.minusSeconds(60)));

        verify(restrictionRepository, never()).save(any());
        assertThat(existing.isDeleted()).isFalse();
    }

    @Test
    void sameRestrictionIdCannotBeReassignedToAnotherCity() {
        CityRestriction existing = stored();
        City tunis = mock(City.class);
        when(tunis.getId()).thenReturn(7L);
        when(restrictionRepository.findById(42L)).thenReturn(Optional.of(existing));
        when(cityRepository.findById(7L)).thenReturn(Optional.of(tunis));

        assertThatThrownBy(() -> service.onRestrictionPublished(new RestrictionPublishedEvent(
                42L, "7", "Tunis", D1, D2, "Sécheresse", List.of(), T2)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("belongs to city 6");
        verify(restrictionRepository, never()).save(any());
    }

    @Test
    void unknownCityRejectsEvent() {
        when(cityRepository.findById(999L)).thenReturn(Optional.empty());
        when(restrictionRepository.findById(42L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.onRestrictionPublished(new RestrictionPublishedEvent(
                42L, "999", null, D1, D2, "Sécheresse", List.of(), T1)))
                .isInstanceOf(CityNotFoundException.class);
        verify(restrictionRepository, never()).save(any());
    }

    @Test
    void invalidPublishedEventsAreRejected() {
        assertThatThrownBy(() -> service.onRestrictionPublished(null))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> service.onRestrictionPublished(new RestrictionPublishedEvent(
                null, "6", null, D1, D2, "Sécheresse", null, T1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("restrictionId");

        assertThatThrownBy(() -> service.onRestrictionPublished(new RestrictionPublishedEvent(
                42L, "6", null, D1, D2, "Sécheresse", null, null)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("occurredAt");

        assertThatThrownBy(() -> service.onRestrictionPublished(new RestrictionPublishedEvent(
                42L, "6", null, null, D2, "Sécheresse", null, T1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("dateDebut");

        assertThatThrownBy(() -> service.onRestrictionPublished(new RestrictionPublishedEvent(
                42L, "6", null, D1, null, "Sécheresse", null, T1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("dateFin");

        assertThatThrownBy(() -> service.onRestrictionPublished(new RestrictionPublishedEvent(
                42L, "6", null, D2, D1, "Sécheresse", null, T1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("dateFin must be on or after");

        assertThatThrownBy(() -> service.onRestrictionPublished(new RestrictionPublishedEvent(
                42L, "6", null, D1, D2, " ", null, T1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("motif");

        assertThatThrownBy(() -> service.onRestrictionPublished(new RestrictionPublishedEvent(
                42L, " ", null, D1, D2, "Sécheresse", null, T1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("villeId");
    }

    @Test
    void invalidDeletedEventsAreRejected() {
        assertThatThrownBy(() -> service.onRestrictionDeleted(null))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> service.onRestrictionDeleted(new RestrictionDeletedEvent(
                null, "6", T1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("restrictionId");

        assertThatThrownBy(() -> service.onRestrictionDeleted(new RestrictionDeletedEvent(
                42L, "6", null)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("occurredAt");

        when(restrictionRepository.findById(42L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.onRestrictionDeleted(new RestrictionDeletedEvent(
                42L, null, T1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("villeId");
    }

    @Test
    void forCityMapsStoredRestrictionsWithCatalogueNameAndDerivedStatus() {
        LocalDate today = LocalDate.now();
        CityRestriction active = new CityRestriction(1L, 6L, today.minusDays(1), today.plusDays(1),
                "Active", false, T1);
        CityRestriction upcoming = new CityRestriction(2L, 6L, today.plusDays(2), today.plusDays(5),
                "À venir", false, T1);
        CityRestriction finished = new CityRestriction(3L, 6L, today.minusDays(5), today.minusDays(2),
                "Terminée", false, T1);
        CityRestriction deleted = new CityRestriction(4L, 6L, null, null, null, true, T2);
        when(restrictionRepository.findByCityIdAndDeletedFalseOrderByDateDebutAsc(6L))
                .thenReturn(List.of(active, upcoming, finished));

        List<CityRestrictionResponse> result = service.forCity(6L);

        assertThat(result).hasSize(3);
        assertThat(result.get(0).restrictionId()).isEqualTo(1L);
        assertThat(result.get(0).cityId()).isEqualTo(6L);
        assertThat(result.get(0).villeId()).isEqualTo("6");
        assertThat(result.get(0).cityName()).isEqualTo("Sfax");
        assertThat(result.get(0).motif()).isEqualTo("Active");
        assertThat(result.get(0).statut()).isEqualTo("ACTIVE");
        assertThat(result.get(0).occurredAt()).isEqualTo(T1);
        assertThat(result.get(1).statut()).isEqualTo("A_VENIR");
        assertThat(result.get(2).statut()).isEqualTo("TERMINEE");
        assertThat(deleted.isDeleted()).isTrue();
    }

    @Test
    void forCityRejectsNullIdAndUnknownCity() {
        assertThatThrownBy(() -> service.forCity(null))
                .isInstanceOf(IllegalArgumentException.class);

        when(cityRepository.findById(999L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.forCity(999L))
                .isInstanceOf(CityNotFoundException.class);
    }

    @Test
    void listAllMapsEveryNonDeletedRestrictionWithCityName() {
        LocalDate today = LocalDate.now();
        CityRestriction sfaxRestriction = new CityRestriction(1L, 6L, today.minusDays(1), today.plusDays(1),
                "Sécheresse", false, T1);
        City tunis = mock(City.class);
        when(tunis.getId()).thenReturn(7L);
        when(tunis.getName()).thenReturn("Tunis");
        CityRestriction tunisRestriction = new CityRestriction(2L, 7L, today.plusDays(1), today.plusDays(3),
                "Travaux", false, T2);
        when(restrictionRepository.findByDeletedFalseOrderByCityIdAscDateDebutAsc())
                .thenReturn(List.of(sfaxRestriction, tunisRestriction));
        when(cityRepository.findAllById(List.of(6L, 7L))).thenReturn(List.of(sfax, tunis));

        List<CityRestrictionResponse> result = service.listAll();

        assertThat(result).hasSize(2);
        assertThat(result.get(0).cityName()).isEqualTo("Sfax");
        assertThat(result.get(0).statut()).isEqualTo("ACTIVE");
        assertThat(result.get(1).cityName()).isEqualTo("Tunis");
        assertThat(result.get(1).statut()).isEqualTo("A_VENIR");
    }

    @Test
    void listAllReturnsEmptyListWithoutQueryingCitiesWhenNothingStored() {
        when(restrictionRepository.findByDeletedFalseOrderByCityIdAscDateDebutAsc())
                .thenReturn(List.of());

        assertThat(service.listAll()).isEmpty();
        verify(cityRepository, never()).findAllById(any());
    }
}
