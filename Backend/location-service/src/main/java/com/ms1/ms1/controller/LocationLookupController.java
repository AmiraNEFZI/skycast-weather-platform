package com.ms1.ms1.controller;

import com.ms1.ms1.dto.CityResponse;
import com.ms1.ms1.service.CityService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/**
 * Integration aliases used by the other microservices.
 *
 * <ul>
 *   <li>MS3 calls {@code GET /locations/{villeId}} (String identifier, e.g. {@code /locations/sfax}).</li>
 *   <li>MS4's current LocationService client calls {@code GET /api/locations/cities/{cityId}}.</li>
 * </ul>
 *
 * <p>The canonical public endpoints remain {@code GET /cities/{cityId}} and
 * {@code GET /cities/by-ville/{villeId}}.</p>
 */
@RestController
public class LocationLookupController {

    private final CityService cityService;

    public LocationLookupController(CityService cityService) {
        this.cityService = cityService;
    }

    @GetMapping("/locations/{villeId}")
    public CityResponse byVilleId(@PathVariable String villeId) {
        return cityService.getByVilleId(villeId);
    }

    @GetMapping("/api/locations/cities/{cityId}")
    public CityResponse byId(@PathVariable Long cityId) {
        return cityService.getById(cityId);
    }
}
