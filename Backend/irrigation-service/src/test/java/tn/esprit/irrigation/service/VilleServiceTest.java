package tn.esprit.irrigation.service;

import feign.FeignException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.irrigation.client.LocationClient;
import tn.esprit.irrigation.client.dto.VilleDto;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VilleServiceTest {

    @Mock
    private LocationClient locationClient;

    @InjectMocks
    private VilleService villeService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(villeService, "verificationEnabled", false);
    }

    @Test
    void resoudreSansNomUtiliseMs1QuandDisponible() {
        when(locationClient.getById(12L)).thenReturn(villeDto("Sfax"));

        VilleInfo info = villeService.resoudre("12", null);

        assertEquals("Sfax", info.nom());
        assertEquals(34.7, info.latitude());
    }

    @Test
    void resoudreSansNomRetourneNullEtNeCachePasUneErreurMs1() {
        when(locationClient.getById(12L))
                .thenThrow(new RuntimeException("MS1 indisponible"))
                .thenReturn(villeDto("Sfax"));

        VilleInfo firstResult = villeService.resoudre("12", null);
        VilleInfo retryResult = villeService.resoudre("12", null);

        assertNull(firstResult.nom());
        assertEquals("Sfax", retryResult.nom());
        verify(locationClient, times(2)).getById(12L);
    }

    @Test
    void verificationActiveConserveLe404Ms1() {
        ReflectionTestUtils.setField(villeService, "verificationEnabled", true);
        FeignException.NotFound notFound = mock(FeignException.NotFound.class);
        when(locationClient.getById(12L)).thenThrow(notFound);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> villeService.resoudre("12", null)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }

    private VilleDto villeDto(String name) {
        return new VilleDto(12L, name, new BigDecimal("34.7"), new BigDecimal("10.8"), 1L, 1L);
    }
}
