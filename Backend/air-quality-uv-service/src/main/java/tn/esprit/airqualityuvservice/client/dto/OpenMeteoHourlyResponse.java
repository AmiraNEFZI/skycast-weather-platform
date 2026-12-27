package tn.esprit.airqualityuvservice.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.List;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class OpenMeteoHourlyResponse {

    private Hourly hourly;

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Hourly {

        private List<String> time;

        @JsonProperty("us_aqi")
        private List<Integer> usAqi;

        @JsonProperty("pm2_5")
        private List<Double> pm25;

        private List<Double> pm10;

        @JsonProperty("uv_index")
        private List<Double> uvIndex;
    }
}