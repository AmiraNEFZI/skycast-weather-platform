package com.ms1.ms1.controller;

import com.ms1.ms1.dto.CityRestrictionResponse;
import com.ms1.ms1.service.CityRestrictionService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Read-only projection of irrigation restrictions kept up to date asynchronously from MS2's
 * RabbitMQ events. This is separate from the synchronous OpenFeign endpoint
 * {@code GET /cities/{cityId}/restrictions}, which proxies MS2 directly.
 */
@RestController
public class CityRestrictionReadModelController {

    private final CityRestrictionService cityRestrictionService;

    public CityRestrictionReadModelController(CityRestrictionService cityRestrictionService) {
        this.cityRestrictionService = cityRestrictionService;
    }

    /** Restrictions known by MS1 for a city, status derived from dates; 404 if city unknown. */
    @GetMapping("/cities/{cityId}/irrigation-restrictions")
    public List<CityRestrictionResponse> restrictionsForCity(@PathVariable Long cityId) {
        return cityRestrictionService.forCity(cityId);
    }

    /** All restrictions synchronized into MS1, used by the admin irrigation view. */
    @GetMapping("/locations/restrictions")
    public List<CityRestrictionResponse> allRestrictions() {
        return cityRestrictionService.listAll();
    }
}
