package com.skycast.favoritespreferences.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.client.RestClientException;

@Service
public class LocationService {
    
    @Value("${ms1.location-service.url:http://localhost:8081/api}")
    private String ms1BaseUrl;
    
    private final RestTemplate restTemplate;
    
    public LocationService(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }
    
    /**
     * Validate cityId with MS1 (Location & Geocoding Service)
     * GET /api/locations/cities/{id}
     */
    public void validateCity(Long cityId) {
        try {
            String url = ms1BaseUrl + "/locations/cities/" + cityId;
            // This will throw RestClientException if city not found (404)
            restTemplate.getForObject(url, Object.class);
        } catch (RestClientException e) {
            throw new RuntimeException("Invalid cityId: " + cityId + ". City not found in Location Service.", e);
        }
    }
}
