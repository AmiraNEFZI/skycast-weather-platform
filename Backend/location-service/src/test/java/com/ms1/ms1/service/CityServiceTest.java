package com.ms1.ms1.service;

import com.ms1.ms1.event.LocationDeletedEvent;
import com.ms1.ms1.exception.CityNotFoundException;
import com.ms1.ms1.model.City;
import com.ms1.ms1.repository.CityRepository;
import com.ms1.ms1.repository.CountryRepository;
import com.ms1.ms1.repository.TimezoneRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CityServiceTest {

    private final CityRepository cityRepository = mock(CityRepository.class);
    private final CountryRepository countryRepository = mock(CountryRepository.class);
    private final TimezoneRepository timezoneRepository = mock(TimezoneRepository.class);
    private final ApplicationEventPublisher eventPublisher = mock(ApplicationEventPublisher.class);
    private final CityService service = new CityService(
            cityRepository, countryRepository, timezoneRepository, eventPublisher);

    @Test
    void deleteRemovesCityAndPublishesRichLocationDeletedEvent() {
        var city = mock(City.class);
        when(city.getId()).thenReturn(7L);
        when(city.getVilleId()).thenReturn("sfax");
        when(city.getName()).thenReturn("Sfax");
        when(cityRepository.findById(7L)).thenReturn(Optional.of(city));

        service.delete(7L);

        verify(cityRepository).delete(city);

        var captor = ArgumentCaptor.forClass(LocationDeletedEvent.class);
        verify(eventPublisher).publishEvent(captor.capture());
        LocationDeletedEvent event = captor.getValue();
        assertThat(event.cityId()).isEqualTo(7L);
        assertThat(event.villeId()).isEqualTo("sfax");
        assertThat(event.cityName()).isEqualTo("Sfax");
        assertThat(event.occurredAt()).isNotNull();
    }

    @Test
    void deleteUnknownCityThrowsAndPublishesNothing() {
        when(cityRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(99L))
                .isInstanceOf(CityNotFoundException.class);

        verify(cityRepository, never()).delete(any(City.class));
        verify(eventPublisher, never()).publishEvent(any());
    }
}
