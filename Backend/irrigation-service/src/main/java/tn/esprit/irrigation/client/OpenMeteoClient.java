package tn.esprit.irrigation.client;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Component
public class OpenMeteoClient {
    private final RestClient rest;

    public OpenMeteoClient(@Value("${openmeteo.base-url}") String baseUrl) {
        var factory = new org.springframework.http.client.SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(3000);
        factory.setReadTimeout(5000);
        this.rest = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(factory)
                .build();
    }

    /** ET0 et pluie (mm) des derniers jours ; le dernier élément est aujourd'hui (jour non terminé). */
    public List<MeteoJour> recuperer(double latitude, double longitude, int joursPasses) {
        OpenMeteoResponse r = rest.get()
            .uri(u -> u.queryParam("latitude", latitude)
                       .queryParam("longitude", longitude)
                       .queryParam("daily", "et0_fao_evapotranspiration,precipitation_sum")
                       .queryParam("past_days", joursPasses)
                       .queryParam("forecast_days", 1)
                       .queryParam("timezone", "auto")
                       .build())
            .retrieve()
            .body(OpenMeteoResponse.class);

        List<MeteoJour> out = new ArrayList<>();
        if (r == null || r.daily() == null || r.daily().time() == null) return out;
        var d = r.daily();
        for (int i = 0; i < d.time().size(); i++) {
            Double et0 = i < d.et0_fao_evapotranspiration().size() ? d.et0_fao_evapotranspiration().get(i) : null;
            Double pluie = i < d.precipitation_sum().size() ? d.precipitation_sum().get(i) : null;
            out.add(new MeteoJour(LocalDate.parse(d.time().get(i)), et0, pluie));
        }
        log.info("Open-Meteo : {} jours reçus", out.size());
        return out;
    }
}
