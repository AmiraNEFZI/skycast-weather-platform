package com.ms1.ms1.controller;

import com.ms1.ms1.dto.GeocodingResultResponse;
import com.ms1.ms1.service.GeocodingService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Looks up places by name through Open-Meteo (external). Read-only. */
@RestController
@RequestMapping("/cities/geocode")
public class GeocodingController {

    private final GeocodingService geocodingService;

    public GeocodingController(GeocodingService geocodingService) {
        this.geocodingService = geocodingService;
    }

    @GetMapping
    public List<GeocodingResultResponse> geocode(
            @RequestParam @NotBlank @Size(min = 2, max = 100) String name,
            @RequestParam(defaultValue = "5") @Min(1) @Max(10) int count) {
        return geocodingService.geocode(name, count);
    }
}
