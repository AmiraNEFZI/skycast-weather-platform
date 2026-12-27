package tn.esprit.notificationalert.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;
import java.time.Instant;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AirQualityUpdatedEvent(
        String eventId,
        Long localisationId,
        Instant observeLe,
        Integer usAqi,
        BigDecimal pm25,
        BigDecimal pm10,
        BigDecimal uvIndex
) {
}