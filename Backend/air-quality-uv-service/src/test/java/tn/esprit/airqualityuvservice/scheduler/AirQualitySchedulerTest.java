package tn.esprit.airqualityuvservice.scheduler;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.airqualityuvservice.model.ReleveAirQualityUV;
import tn.esprit.airqualityuvservice.service.AirQualityService;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AirQualitySchedulerTest {

    @Test
    void ignoreUneVilleSupprimeeSansBloquerLesAutresVilles() {
        AirQualityService service = mock(AirQualityService.class);
        when(service.sync(1L)).thenThrow(new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Ville introuvable dans MS1"));
        when(service.sync(2L)).thenReturn(ReleveAirQualityUV.builder()
                .villeId(2L).usAqi(40).uvIndex(3.5).build());

        AirQualityScheduler scheduler =
                new AirQualityScheduler(service, List.of(1L, 2L));

        assertDoesNotThrow(scheduler::synchroniserMesures);
        verify(service).sync(1L);
        verify(service).sync(2L);
    }
}
