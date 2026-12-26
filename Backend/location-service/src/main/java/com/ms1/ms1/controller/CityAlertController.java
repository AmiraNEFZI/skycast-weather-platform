package com.ms1.ms1.controller;

import com.ms1.ms1.dto.CityAlertResponse;
import com.ms1.ms1.service.CityAlertService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Public city-alert read model, kept up to date asynchronously from MS5's RabbitMQ events.
 *
 * <p>This endpoint is read-only and lives under {@code /cities/**}, which is already permitted
 * without a token by {@code SecurityConfig} and the Gateway GET rules.</p>
 */
@RestController
public class CityAlertController {

    private final CityAlertService cityAlertService;

    public CityAlertController(CityAlertService cityAlertService) {
        this.cityAlertService = cityAlertService;
    }

    /** Active alerts for a city, most recent first; 404 if the city does not exist in MS1. */
    @GetMapping("/cities/{cityId}/alerts")
    public List<CityAlertResponse> activeAlerts(@PathVariable Long cityId) {
        return cityAlertService.activeForCity(cityId);
    }
}
