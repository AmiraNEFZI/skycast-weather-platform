package com.ms1.ms1.controller;

import com.ms1.ms1.dto.CityResponse;
import com.ms1.ms1.dto.NearbyCityResponse;
import com.ms1.ms1.service.CatalogSyncService;
import com.ms1.ms1.service.CityService;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Public city endpoints (user role). */
@RestController
@RequestMapping("/cities")
public class CityController {

    private final CityService cityService;
    private final CatalogSyncService catalogSyncService;

    public CityController(CityService cityService, CatalogSyncService catalogSyncService) {
        this.cityService = cityService;
        this.catalogSyncService = catalogSyncService;
    }

    /** Searches Open-Meteo by name (always one result), stores it in PostgreSQL and returns it. */
    @GetMapping
    public List<CityResponse> search(
            @RequestParam @NotBlank @Size(min = 2, max = 100) String name) {
        return catalogSyncService.searchAndStore(name);
    }

    @GetMapping("/nearby")
    public List<NearbyCityResponse> nearby(
            @RequestParam @NotNull @DecimalMin("-90") @DecimalMax("90") Double latitude,
            @RequestParam @NotNull @DecimalMin("-180") @DecimalMax("180") Double longitude,
            @RequestParam(defaultValue = "50") @DecimalMin("0.1") @DecimalMax("500") Double radius) {
        return cityService.findNearby(latitude, longitude, radius);
    }

    @GetMapping("/{cityId}")
    public CityResponse getById(@PathVariable Long cityId) {
        return cityService.getById(cityId);
    }
}
