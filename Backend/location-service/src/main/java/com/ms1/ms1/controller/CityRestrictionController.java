package com.ms1.ms1.controller;

import com.ms1.ms1.dto.RestrictionResponse;
import com.ms1.ms1.service.IrrigationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * City enrichment backed by a synchronous OpenFeign call to MS2 ({@code irrigation-service}).
 *
 * <p>Unlike the public catalogue reads, this route requires an authenticated Keycloak USER or ADMIN
 * token (see {@code SecurityConfig}), because MS2 restricts active restrictions to authenticated
 * users. MS1 forwards that token to MS2.</p>
 */
@RestController
public class CityRestrictionController {

    private final IrrigationService irrigationService;

    public CityRestrictionController(IrrigationService irrigationService) {
        this.irrigationService = irrigationService;
    }

    /** Active watering restrictions for a city (MS1 validates the city, then asks MS2). */
    @GetMapping("/cities/{cityId}/restrictions")
    public List<RestrictionResponse> activeRestrictions(@PathVariable Long cityId) {
        return irrigationService.findActiveRestrictions(cityId);
    }
}
