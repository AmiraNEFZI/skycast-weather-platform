package tn.esprit.airqualityuvservice.mapper;

import org.springframework.stereotype.Component;
import tn.esprit.airqualityuvservice.client.dto.OpenMeteoHourlyResponse;
import tn.esprit.airqualityuvservice.model.ReleveAirQualityUV;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

@Component
public class HistoricalAirQualityMapper {

    public List<ReleveAirQualityUV> convert(
            Long villeId, OpenMeteoHourlyResponse response) {

        if (response == null || response.getHourly() == null
                || response.getHourly().getTime() == null) {
            throw new IllegalArgumentException("Réponse horaire invalide");
        }

        var hourly = response.getHourly();
        int size = hourly.getTime().size();

        if (hourly.getUsAqi() == null || hourly.getUsAqi().size() != size
                || hourly.getPm25() == null || hourly.getPm25().size() != size
                || hourly.getPm10() == null || hourly.getPm10().size() != size
                || hourly.getUvIndex() == null || hourly.getUvIndex().size() != size) {
            throw new IllegalArgumentException("Tableaux horaires incohérents");
        }

        Instant now = Instant.now();
        Instant start = now.minus(168, ChronoUnit.HOURS);
        List<ReleveAirQualityUV> result = new ArrayList<>();

        for (int i = 0; i < size; i++) {
            Instant timestamp = LocalDateTime.parse(hourly.getTime().get(i))
                    .toInstant(ZoneOffset.UTC);

            if (timestamp.isBefore(start) || timestamp.isAfter(now)) {
                continue;
            }

            Integer aqi = hourly.getUsAqi().get(i);
            Double pm25 = hourly.getPm25().get(i);
            Double pm10 = hourly.getPm10().get(i);
            Double uv = hourly.getUvIndex().get(i);

            // Ignore une heure pour laquelle tous les indicateurs sont absents.
            if (aqi == null && pm25 == null && pm10 == null && uv == null) {
                continue;
            }

            result.add(ReleveAirQualityUV.builder()
                    .villeId(villeId)
                    .timestamp(timestamp)
                    .usAqi(aqi)
                    .pm25(pm25)
                    .pm10(pm10)
                    .uvIndex(uv)
                    .source("OPEN_METEO")
                    .build());
        }

        return result;
    }
}