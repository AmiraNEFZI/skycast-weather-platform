package tn.esprit.airqualityuvservice.messaging;

public record AirQualityEvent(
        String eventId,
        Long localisationId,
        String observeLe,
        Integer usAqi,
        Double pm25,
        Double pm10,
        Double uvIndex
) {
}