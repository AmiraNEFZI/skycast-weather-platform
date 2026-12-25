package com.skycast.favoritespreferences;

import com.skycast.favoritespreferences.dto.UserPreferencesDTO;
import com.skycast.favoritespreferences.entity.UserPreferences;
import com.skycast.favoritespreferences.repository.UserPreferencesRepository;
import com.skycast.favoritespreferences.service.LocationService;
import com.skycast.favoritespreferences.service.UserPreferencesService;
import feign.FeignException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** La ville par defaut choisie par l'admin doit exister dans MS1. */
class DefaultCityValidationTest {

    private UserPreferencesRepository preferences;
    private LocationService locationService;
    private UserPreferencesService service;

    @BeforeEach
    void setUp() {
        preferences = mock(UserPreferencesRepository.class);
        locationService = mock(LocationService.class);
        service = new UserPreferencesService(preferences, null, locationService);
        ReflectionTestUtils.setField(service, "validateCityWithMs1", true);
        when(preferences.findByUserId("u1")).thenReturn(
                Optional.of(UserPreferences.builder().userId("u1").defaultCityId(1L).build()));
        when(preferences.save(any(UserPreferences.class))).thenAnswer(call -> call.getArgument(0));
    }

    @Test
    void villeExistanteEstEnregistree() {
        assertEquals(6L, update(6L).getDefaultCityId());
        verify(locationService).getCity(6L);
    }

    @Test
    void villeInconnueDeMs1NEstPasEnregistree() {
        when(locationService.getCity(999L)).thenThrow(mock(FeignException.NotFound.class));

        assertThrows(FeignException.NotFound.class, () -> update(999L));
        verify(preferences, never()).save(any());
    }

    @Test
    void villeInchangeeNAppellePasMs1() {
        update(1L);
        verifyNoInteractions(locationService);
    }

    private UserPreferencesDTO update(Long cityId) {
        return service.updatePreferencesForUser("u1", UserPreferencesDTO.builder().defaultCityId(cityId).build());
    }
}
