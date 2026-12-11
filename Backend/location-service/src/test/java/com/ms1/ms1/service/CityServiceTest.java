package com.ms1.ms1.service;

import com.ms1.ms1.event.LocationDeletedEvent;
import com.ms1.ms1.exception.CityNotFoundException;
import com.ms1.ms1.model.City;
import com.ms1.ms1.repository.CityRepository;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CityServiceTest {

    private final CityRepository cityRepository = mock(CityRepository.class);
    private final ApplicationEventPublisher eventPublisher = mock(ApplicationEventPublisher.class);
    private final CityService service = new CityService(cityRepository, eventPublisher);

    @Test
    void deleteRemovesCityAndPublishesLocationDeleted() {
        var city = mock(City.class);
        when(cityRepository.findById(7L)).thenReturn(Optional.of(city));

        service.delete(7L);

        verify(cityRepository).delete(city);
        verify(eventPublisher).publishEvent(new LocationDeletedEvent(7L));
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
