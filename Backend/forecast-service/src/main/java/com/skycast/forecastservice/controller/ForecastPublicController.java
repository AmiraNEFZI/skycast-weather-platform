package com.skycast.forecastservice.controller;

import com.skycast.forecastservice.dto.CurrentWeatherDto;
import com.skycast.forecastservice.dto.response.PrevisionHoraireResponse;
import com.skycast.forecastservice.dto.response.PrevisionQuotidienneResponse;
import com.skycast.forecastservice.service.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/forecasts")
@RequiredArgsConstructor
@Tag(name = "Forecasts", description = "Consultation des prévisions météo")
public class ForecastPublicController {

    private final PrevisionHoraireService previsionHoraireService;
    private final PrevisionQuotidienneService previsionQuotidienneService;
    private final CurrentWeatherService currentWeatherService;
    private final SynchronisationService synchronisationService;
    private final ConfigurationSynchronisationService configService;
    private final ConcurrentSyncService concurrentSyncService;

    private static final int STALE_DATA_HOURS = 3;

    @Operation(summary = "Prévisions horaires d'une ville")
    @GetMapping("/horaires/{villeId}")
    public ResponseEntity<?> getHoraires(@PathVariable String villeId) {
        try {
            List<PrevisionHoraireResponse> horaires = previsionHoraireService.getByVilleId(villeId);
            
            // Auto-sync if no data or data is stale
            if (horaires.isEmpty()) {
                log.info("[MS3] No hourly data for villeId={}. Triggering auto-sync...", villeId);
                try {
                    autoSyncCity(villeId);
                    horaires = previsionHoraireService.getByVilleId(villeId);
                } catch (Exception e) {
                    log.warn("[MS3] Auto-sync failed: {}, returning empty with 503", e.getMessage());
                }
            }
            
            if (horaires.isEmpty()) {
                return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("error", "Prévisions indisponibles", "villeId", villeId));
            }
            
            return ResponseEntity.ok(horaires);
        } catch (Exception e) {
            log.error("[MS3] Error fetching hourly forecasts for villeId={}: {}", villeId, e.getMessage());
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(Map.of("error", "Ville introuvable", "villeId", villeId));
        }
    }

    @Operation(summary = "Prévisions quotidiennes d'une ville sur 7 jours")
    @GetMapping("/quotidiennes/{villeId}")
    public ResponseEntity<?> getQuotidiennes(@PathVariable String villeId) {
        try {
            List<PrevisionQuotidienneResponse> quotidiennes = previsionQuotidienneService.getByVilleId(villeId);
            
            // Auto-sync if no data or data is stale
            if (quotidiennes.isEmpty()) {
                log.info("[MS3] No daily data for villeId={}. Triggering auto-sync...", villeId);
                try {
                    autoSyncCity(villeId);
                    quotidiennes = previsionQuotidienneService.getByVilleId(villeId);
                } catch (Exception e) {
                    log.warn("[MS3] Auto-sync failed: {}, returning empty with 503", e.getMessage());
                }
            }
            
            if (quotidiennes.isEmpty()) {
                return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("error", "Prévisions indisponibles", "villeId", villeId));
            }
            
            return ResponseEntity.ok(quotidiennes);
        } catch (Exception e) {
            log.error("[MS3] Error fetching daily forecasts for villeId={}: {}", villeId, e.getMessage());
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(Map.of("error", "Ville introuvable", "villeId", villeId));
        }
    }

    @Operation(summary = "Météo actuelle d'une ville (cachée 10 minutes)")
    @GetMapping("/actuelle/{villeId}")
    public ResponseEntity<?> getCurrentWeather(@PathVariable String villeId) {
        try {
            CurrentWeatherDto current = currentWeatherService.getCurrentWeather(villeId);
            
            // Auto-sync if no data
            if (current == null || current.getObservationTime() == null) {
                log.info("[MS3] No current weather for villeId={}. Triggering auto-sync...", villeId);
                try {
                    autoSyncCity(villeId);
                    current = currentWeatherService.getCurrentWeather(villeId);
                } catch (Exception e) {
                    log.warn("[MS3] Auto-sync failed: {}, returning empty with 503", e.getMessage());
                }
            }
            
            if (current == null) {
                return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("error", "Météo indisponible", "villeId", villeId));
            }
            
            return ResponseEntity.ok(current);
        } catch (Exception e) {
            log.error("[MS3] Error fetching current weather for villeId={}: {}", villeId, e.getMessage());
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(Map.of("error", "Ville introuvable", "villeId", villeId));
        }
    }

    /**
     * Auto-sync city: create config if missing and synchronize from OpenMeteo
     * Idempotent: safe to call multiple times
     * Uses locking to ensure only one sync per city at a time
     * 
     * Ne jette JAMAIS d'exception - les erreurs sont loggées seulement
     */
    private void autoSyncCity(String villeId) {
        try {
            concurrentSyncService.executeSyncLocked(villeId, () -> {
                try {
                    // Create sync config if it doesn't exist (idempotent)
                    var config = configService.getOrCreateDefault(villeId);
                    
                    // Skip if admin disabled this city
                    if (config == null || !Boolean.TRUE.equals(config.getActive())) {
                        log.debug("[MS3] Sync config disabled or missing for villeId={}", villeId);
                        return;
                    }
                    
                    // Trigger synchronization
                    synchronisationService.forcerSynchronisation(villeId);
                } catch (Exception e) {
                    log.warn("[MS3] Sync error for villeId={}: {}", villeId, e.getMessage());
                    // Don't rethrow - let caller handle gracefully
                }
            });
        } catch (Exception e) {
            log.warn("[MS3] Auto-sync lock/execution failed for villeId={}: {}", villeId, e.getMessage());
            // Don't throw - let controller return empty data with 503
        }
    }
}