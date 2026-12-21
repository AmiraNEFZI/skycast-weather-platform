package com.ms1.ms1.client;

import com.ms1.ms1.dto.OpenMeteoSearchResponse;
import com.ms1.ms1.exception.GeocodingUnavailableException;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** Calls the external Open-Meteo Geocoding API. Writes nothing to PostgreSQL. */
@Component
public class OpenMeteoGeocodingClient {

    private final RestClient restClient;

    public OpenMeteoGeocodingClient(RestClient openMeteoRestClient) {
        this.restClient = openMeteoRestClient;
    }

    public OpenMeteoSearchResponse search(String name, int count) {
        try {
            return restClient.get()
                    .uri(uriBuilder -> uriBuilder.path("/search")
                            .queryParam("name", name)
                            .queryParam("count", count)
                            .queryParam("language", "en")
                            .queryParam("format", "json")
                            .build())
                    .retrieve()
                    .body(OpenMeteoSearchResponse.class);
        } catch (RestClientException ex) {
            throw new GeocodingUnavailableException("Open-Meteo geocoding request failed", ex);
        }
    }
}
