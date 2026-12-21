package tn.esprit.airqualityuvservice.mapper;

import org.springframework.stereotype.Component;
import tn.esprit.airqualityuvservice.client.dto.OpenMeteoResponse;
import tn.esprit.airqualityuvservice.model.ReleveAirQualityUV;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

@Component
public class AirQualityMapper {

    public ReleveAirQualityUV fromOpenMeteo(
            Integer villeId,
            OpenMeteoResponse response) {

        if (response == null
                || response.getCurrent() == null
                || response.getCurrent().getTime() == null) {

            throw new IllegalStateException(
                    "Aucune mesure valide recue depuis Open-Meteo"
            );
        }

        OpenMeteoResponse.Current current =
                response.getCurrent();

        Instant timestamp =
                LocalDateTime.parse(current.getTime())
                        .toInstant(ZoneOffset.UTC);

        return ReleveAirQualityUV.builder()
                .villeId(villeId)
                .timestamp(timestamp)
                .usAqi(current.getUsAqi())
                .pm25(current.getPm25())
                .pm10(current.getPm10())
                .uvIndex(current.getUvIndex())
                .source("OPEN_METEO")
                .build();
    }
}