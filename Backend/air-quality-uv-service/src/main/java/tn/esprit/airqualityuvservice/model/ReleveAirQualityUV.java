package tn.esprit.airqualityuvservice.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReleveAirQualityUV {

    private Integer villeId;

    private Instant timestamp;

    private Integer usAqi;

    private Double pm25;

    private Double pm10;

    private Double uvIndex;

    private String source;
}