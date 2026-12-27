package com.skycast.forecastservice.controller;

import com.skycast.forecastservice.dto.CurrentWeatherDto;
import com.skycast.forecastservice.dto.response.PrevisionHoraireResponse;
import com.skycast.forecastservice.dto.response.PrevisionQuotidienneResponse;
import com.skycast.forecastservice.service.CurrentWeatherService;
import com.skycast.forecastservice.service.PrevisionHoraireService;
import com.skycast.forecastservice.service.PrevisionQuotidienneService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/forecasts")
@RequiredArgsConstructor
@Tag(name = "Forecasts", description = "Consultation des prévisions météo")
public class ForecastPublicController {

    private final PrevisionHoraireService previsionHoraireService;
    private final PrevisionQuotidienneService previsionQuotidienneService;
    private final CurrentWeatherService currentWeatherService;

    @Operation(summary = "Prévisions horaires d'une ville")
    @GetMapping("/horaires/{villeId}")
    public ResponseEntity<List<PrevisionHoraireResponse>> getHoraires(@PathVariable String villeId) {
        return ResponseEntity.ok(previsionHoraireService.getByVilleId(villeId));
    }

    @Operation(summary = "Prévisions quotidiennes d'une ville sur 7 jours")
    @GetMapping("/quotidiennes/{villeId}")
    public ResponseEntity<List<PrevisionQuotidienneResponse>> getQuotidiennes(@PathVariable String villeId) {
        return ResponseEntity.ok(previsionQuotidienneService.getByVilleId(villeId));
    }

    @Operation(summary = "Météo actuelle d'une ville (cachée 10 minutes)")
    @GetMapping("/actuelle/{villeId}")
    public ResponseEntity<CurrentWeatherDto> getCurrentWeather(@PathVariable String villeId) {
        return ResponseEntity.ok(currentWeatherService.getCurrentWeather(villeId));
    }
}
