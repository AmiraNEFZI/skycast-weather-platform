package tn.esprit.irrigation.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import tn.esprit.irrigation.client.ForecastFeignClient;
import tn.esprit.irrigation.client.LocationClient;
import tn.esprit.irrigation.client.dto.PrevisionHoraireDto;
import tn.esprit.irrigation.client.dto.VilleDto;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Endpoints diagnostic admin pour tester la communication avec MS1 et MS3
 */
@Slf4j
@RestController
@RequestMapping("/api/irrigation/admin/diagnostic")
@RequiredArgsConstructor
public class AdminDiagnosticController {

    private final LocationClient locationClient;
    private final ForecastFeignClient forecastFeignClient;

    /**
     * Diagnostic MS1 : récupérer informations ville par cityId
     * GET /api/irrigation/admin/diagnostic/ville/2464470
     */
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/ville/{cityId}")
    public ResponseEntity<Map<String, Object>> diagnosticVille(@PathVariable Long cityId) {
        log.info("[Diagnostic] Test MS1 pour cityId={}", cityId);
        
        try {
            VilleDto ville = locationClient.getById(cityId);
            
            Map<String, Object> response = new LinkedHashMap<>();
            response.put("success", true);
            response.put("service", "MS1 (location-service)");
            response.put("cityId", cityId);
            response.put("data", ville);
            
            log.info("[Diagnostic] MS1 OK : {}", ville);
            return ResponseEntity.ok(response);
            
        } catch (Exception ex) {
            log.error("[Diagnostic] MS1 erreur : {}", ex.getMessage());
            
            Map<String, Object> response = new LinkedHashMap<>();
            response.put("success", false);
            response.put("service", "MS1 (location-service)");
            response.put("cityId", cityId);
            response.put("error", ex.getClass().getSimpleName());
            response.put("message", ex.getMessage());
            
            return ResponseEntity.status(503).body(response);
        }
    }

    /**
     * Diagnostic MS3 : récupérer prévisions météo par villeId (OpenMeteo)
     * GET /api/irrigation/admin/diagnostic/previsions/tunis
     */
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/previsions/{villeId}")
    public ResponseEntity<Map<String, Object>> diagnosticPrevisions(@PathVariable String villeId) {
        
        log.info("[Diagnostic] Test MS3 pour villeId={}", villeId);
        
        try {
            List<PrevisionHoraireDto> previsions = forecastFeignClient.horaires(villeId);
            
            Map<String, Object> response = new LinkedHashMap<>();
            response.put("success", true);
            response.put("service", "MS3 (forecast-service)");
            response.put("villeId", villeId);
            response.put("count", previsions != null ? previsions.size() : 0);
            response.put("data", previsions);
            
            log.info("[Diagnostic] MS3 OK : {} prévisions", previsions != null ? previsions.size() : 0);
            return ResponseEntity.ok(response);
            
        } catch (Exception ex) {
            log.error("[Diagnostic] MS3 erreur : {}", ex.getMessage());
            
            Map<String, Object> response = new LinkedHashMap<>();
            response.put("success", false);
            response.put("service", "MS3 (forecast-service)");
            response.put("villeId", villeId);
            response.put("error", ex.getClass().getSimpleName());
            response.put("message", ex.getMessage());
            
            return ResponseEntity.status(503).body(response);
        }
    }
}
