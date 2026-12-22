package com.ms1.ms1.service;

import com.ms1.ms1.dto.CityValidationRequest;
import com.ms1.ms1.repository.CityRepository;
import com.ms1.ms1.repository.CountryRepository;
import com.ms1.ms1.repository.TimezoneRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CityValidationServiceTest {

    private final CityRepository cityRepository = mock(CityRepository.class);
    private final CountryRepository countryRepository = mock(CountryRepository.class);
    private final TimezoneRepository timezoneRepository = mock(TimezoneRepository.class);
    private final CityValidationService service = new CityValidationService(
            cityRepository, countryRepository, timezoneRepository);

    @Test
    void acceptsAValidCandidate() {
        when(countryRepository.existsById(1L)).thenReturn(true);
        when(timezoneRepository.existsById(2L)).thenReturn(true);
        when(cityRepository.findByCountryIdAndNameIgnoreCase(1L, "Sfax")).thenReturn(Optional.empty());
        when(cityRepository.existsByVilleId("sfax")).thenReturn(false);

        var result = service.validate(List.of(new CityValidationRequest(
                "Sfax", new BigDecimal("34.740600"), new BigDecimal("10.760300"),
                1L, 2L, 2467454L, "sfax"))).get(0);

        assertThat(result.valid()).isTrue();
        assertThat(result.errors()).isEmpty();
    }

    @Test
    void reportsInvalidCoordinatesMissingReferencesAndBadSlug() {
        when(countryRepository.existsById(1L)).thenReturn(false);
        when(timezoneRepository.existsById(2L)).thenReturn(false);

        var result = service.validate(List.of(new CityValidationRequest(
                "Nowhere", new BigDecimal("91"), new BigDecimal("181"),
                1L, 2L, null, "Bad Slug"))).get(0);

        assertThat(result.valid()).isFalse();
        assertThat(result.errors()).contains(
                "latitude must be between -90 and 90",
                "longitude must be between -180 and 180",
                "country not found: 1",
                "time zone not found: 2",
                "villeId must be a lowercase slug such as 'sfax' or 'la-marsa'");
    }

    @Test
    void rejectsDuplicateNameInSameCountry() {
        when(countryRepository.existsById(1L)).thenReturn(true);
        when(timezoneRepository.existsById(2L)).thenReturn(true);
        var existing = mock(com.ms1.ms1.model.City.class);
        when(existing.getId()).thenReturn(42L);
        when(cityRepository.findByCountryIdAndNameIgnoreCase(1L, "Tunis")).thenReturn(Optional.of(existing));

        var result = service.validate(List.of(new CityValidationRequest(
                "Tunis", new BigDecimal("36.8"), new BigDecimal("10.18"),
                1L, 2L, null, null))).get(0);

        assertThat(result.valid()).isFalse();
        assertThat(result.errors()).anyMatch(error -> error.contains("same name already exists"));
    }
}
