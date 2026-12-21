package com.ms1.ms1.service;

import com.ms1.ms1.client.OpenMeteoGeocodingClient;
import com.ms1.ms1.dto.GeocodingResultResponse;
import com.ms1.ms1.dto.OpenMeteoSearchResponse.OpenMeteoPlace;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

@Service
public class GeocodingService {

    private final OpenMeteoGeocodingClient client;

    public GeocodingService(OpenMeteoGeocodingClient client) {
        this.client = client;
    }

    /**
     * Searches places by name through Open-Meteo. Only populated places (cities/towns) are kept,
     * and incomplete or out-of-range entries are dropped. Nothing is saved here.
     */
    public List<GeocodingResultResponse> geocode(String name, int count) {
        var response = client.search(name.trim(), count);
        if (response == null || response.results() == null) {
            return List.of();
        }
        return response.results().stream()
                .filter(GeocodingService::isValid)
                .map(GeocodingService::toResponse)
                .toList();
    }

    static boolean isValid(OpenMeteoPlace place) {
        return place.id() != null
                && place.name() != null && !place.name().isBlank()
                && place.latitude() != null && place.latitude() >= -90 && place.latitude() <= 90
                && place.longitude() != null && place.longitude() >= -180 && place.longitude() <= 180
                && place.timezone() != null && !place.timezone().isBlank()
                && (place.country_code() != null || place.country() != null)
                && place.feature_code() != null && place.feature_code().startsWith("PPL");
    }

    static GeocodingResultResponse toResponse(OpenMeteoPlace place) {
        return new GeocodingResultResponse(
                place.id(),
                place.name(),
                place.admin1(),
                place.country(),
                place.country_code(),
                place.timezone(),
                BigDecimal.valueOf(place.latitude()),
                BigDecimal.valueOf(place.longitude())
        );
    }
}
