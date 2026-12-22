package com.ms1.ms1.service;

import com.ms1.ms1.client.OpenMeteoGeocodingClient;
import com.ms1.ms1.dto.OpenMeteoSearchResponse;
import com.ms1.ms1.dto.OpenMeteoSearchResponse.OpenMeteoPlace;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GeocodingServiceTest {

    private final OpenMeteoGeocodingClient client = mock(OpenMeteoGeocodingClient.class);
    private final GeocodingService service = new GeocodingService(client);

    @Test
    void keepsValidPopulatedPlacesAndDropsTheRest() {
        var tunis = new OpenMeteoPlace(2464470L, "Tunis", 36.81897, 10.16579,
                "Tunisia", "TN", "Tunis Governorate", "Africa/Tunis", "PPLC");
        var badLatitude = new OpenMeteoPlace(1L, "Nowhere", 123.0, 10.0,
                "X", "XX", null, "UTC", "PPL");
        var noName = new OpenMeteoPlace(2L, " ", 1.0, 1.0, "X", "XX", null, "UTC", "PPL");
        var country = new OpenMeteoPlace(2464461L, "Tunisia", 34.0, 9.0,
                "Tunisia", "TN", null, "Africa/Tunis", "PCLI");
        when(client.search(anyString(), anyInt()))
                .thenReturn(new OpenMeteoSearchResponse(List.of(tunis, badLatitude, noName, country)));

        var results = service.geocode("  tunis ", 5);

        assertThat(results).hasSize(1);
        var first = results.get(0);
        assertThat(first.openMeteoId()).isEqualTo(2464470L);
        assertThat(first.name()).isEqualTo("Tunis");
        assertThat(first.countryCode()).isEqualTo("TN");
        assertThat(first.latitude()).isEqualByComparingTo(new BigDecimal("36.81897"));
    }

    @Test
    void returnsEmptyListWhenProviderHasNoResults() {
        // Open-Meteo omits the "results" field entirely when nothing matches.
        when(client.search(anyString(), anyInt())).thenReturn(new OpenMeteoSearchResponse(null));

        assertThat(service.geocode("zzzzzz", 5)).isEmpty();
    }
}
