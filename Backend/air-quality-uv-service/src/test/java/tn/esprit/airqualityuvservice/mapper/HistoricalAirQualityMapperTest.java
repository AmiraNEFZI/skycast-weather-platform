package tn.esprit.airqualityuvservice.mapper;

import org.junit.jupiter.api.Test;
import tn.esprit.airqualityuvservice.client.dto.OpenMeteoHourlyResponse;
import tn.esprit.airqualityuvservice.model.ReleveAirQualityUV;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class HistoricalAirQualityMapperTest {

    @Test
    void convertitLesHeuresPasseesEtIgnoreLeFutur() {
        LocalDateTime heureActuelle = LocalDateTime.now(ZoneOffset.UTC)
                .truncatedTo(ChronoUnit.HOURS);

        var hourly = new OpenMeteoHourlyResponse.Hourly();
        hourly.setTime(List.of(
                heureActuelle.minusHours(1).toString(),
                heureActuelle.plusHours(2).toString()
        ));
        hourly.setUsAqi(List.of(42, 50));
        hourly.setPm25(List.of(10.5, 12.0));
        hourly.setPm10(List.of(20.0, 24.0));
        hourly.setUvIndex(List.of(1.0, 2.0));

        var response = new OpenMeteoHourlyResponse();
        response.setHourly(hourly);

        List<ReleveAirQualityUV> result =
                new HistoricalAirQualityMapper().convert(1L, response);

        assertEquals(1, result.size());
        assertEquals(1L, result.get(0).getVilleId());
        assertEquals(42, result.get(0).getUsAqi());
        assertEquals("OPEN_METEO", result.get(0).getSource());
    }
}