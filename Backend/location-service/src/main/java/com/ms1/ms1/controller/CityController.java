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

import java.math.BigDecimal;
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

    /**
     * Searches cities by name. Local catalogue matches are returned first; when the catalogue has
     * no match, candidates are imported from Open-Meteo (up to 5) so the result has stable MS1 ids.
     */
    @GetMapping
    public List<CityResponse> search(
            @RequestParam @NotBlank @Size(min = 2, max = 100) String name) {
        return catalogSyncService.search(name);
    }

    @GetMapping("/nearby")
    public List<NearbyCityResponse> nearby(
            @RequestParam @NotNull @DecimalMin("-90") @DecimalMax("90") BigDecimal latitude,
            @RequestParam @NotNull @DecimalMin("-180") @DecimalMax("180") BigDecimal longitude,
            @RequestParam(defaultValue = "50") @DecimalMin("0.1") @DecimalMax("500") BigDecimal radius) {
        return cityService.findNearby(latitude.doubleValue(), longitude.doubleValue(), radius.doubleValue());
    }

    @GetMapping("/by-ville/{villeId}")
    public CityResponse getByVilleId(@PathVariable String villeId) {
        return cityService.getByVilleId(villeId);
    }

    @GetMapping("/{cityId}")
    public CityResponse getById(@PathVariable Long cityId) {
        return cityService.getById(cityId);
    }
}
