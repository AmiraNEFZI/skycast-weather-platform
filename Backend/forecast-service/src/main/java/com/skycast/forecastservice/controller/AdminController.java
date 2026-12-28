package com.skycast.forecastservice.controller;

import com.skycast.forecastservice.dto.request.*;
import com.skycast.forecastservice.dto.response.*;
import com.skycast.forecastservice.enums.*;
import com.skycast.forecastservice.service.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AdminService adminService;
    private final ConfigurationSynchronisationService configService;
    private final PrevisionHoraireService horaireService;
    private final PrevisionQuotidienneService quotidienneService;
    private final SynchronisationService synchronisationService;

    // ═══════════════════════════════════════════════════════════════
    // STATISTICS
    // ═══════════════════════════════════════════════════════════════

    @GetMapping("/statistics")
    public ResponseEntity<AdminStatisticsDto> getStatistics(
            @RequestParam(defaultValue = "today") String period,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime customStart,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime customEnd) {
        return ResponseEntity.ok(adminService.getStatistics(period, customStart, customEnd));
    }

    // ═══════════════════════════════════════════════════════════════
    // ACTIVITIES MANAGEMENT
    // ═══════════════════════════════════════════════════════════════

    @GetMapping("/activities")
    public ResponseEntity<PageResponseDto<AdminActiviteDto>> getAllActivities(
            @RequestParam(required = false) String villeId,
            @RequestParam(required = false) String utilisateurId,
            @RequestParam(required = false) TypeActivite type,
            @RequestParam(required = false) VerdictActivite verdict,
            @RequestParam(required = false) StatutModeration statutModeration,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateDebut,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFin,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "dateCreation") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir) {

        var result = adminService.getAllActivities(
                villeId, utilisateurId, type, verdict, statutModeration, dateDebut, dateFin, search,
                page, size, sortBy, sortDir
        );
        return ResponseEntity.ok(PageResponseDto.of(result));
    }

    @GetMapping("/activities/{id}")
    public ResponseEntity<AdminActiviteDto> getActivity(@PathVariable String id) {
        return ResponseEntity.ok(adminService.getActivityById(id));
    }

    // Les admins ne peuvent PAS créer/modifier/supprimer les activités des utilisateurs
    // Ils peuvent seulement les visualiser et les modérer

    /**
     * Modérer une activité : changer le statut et/ou ajouter une note administrative
     */
    @PutMapping("/activities/{id}/moderate")
    public ResponseEntity<AdminActiviteDto> moderateActivity(
            @PathVariable String id,
            @Valid @RequestBody ModerationRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        String adminId = jwt != null ? jwt.getSubject() : "anonymous";
        return ResponseEntity.ok(adminService.modererActivite(id, request, adminId));
    }

    /**
     * Exporter toutes les activités (optionnellement filtrées par statut)
     */
    @GetMapping("/activities/export")
    public ResponseEntity<List<AdminActiviteDto>> exportActivities(
            @RequestParam(required = false) StatutModeration statut) {
        return ResponseEntity.ok(adminService.exportActivities(statut));
    }

    // ═══════════════════════════════════════════════════════════════
    // SYNC CONFIGURATIONS
    // ═══════════════════════════════════════════════════════════════

    @PostMapping("/sync-configs")
    public ResponseEntity<ConfigurationSynchronisationResponse> creerConfig(
            @Valid @RequestBody ConfigurationSynchronisationRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        String adminId = jwt != null ? jwt.getSubject() : "anonymous";
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(configService.creer(request, adminId));
    }

    @GetMapping("/sync-configs")
    public ResponseEntity<List<ConfigurationSynchronisationResponse>> listerConfigs() {
        return ResponseEntity.ok(configService.getAll());
    }

    @GetMapping("/sync-configs/{id}")
    public ResponseEntity<ConfigurationSynchronisationResponse> getConfig(@PathVariable String id) {
        return ResponseEntity.ok(configService.getById(id));
    }

    @PutMapping("/sync-configs/{id}")
    public ResponseEntity<ConfigurationSynchronisationResponse> modifierConfig(
            @PathVariable String id,
            @Valid @RequestBody ConfigurationSynchronisationRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        String adminId = jwt != null ? jwt.getSubject() : "anonymous";
        return ResponseEntity.ok(configService.modifier(id, request, adminId));
    }

    @DeleteMapping("/sync-configs/{id}")
    public ResponseEntity<Void> supprimerConfig(@PathVariable String id) {
        configService.supprimer(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/sync/{villeId}")
    public ResponseEntity<Void> forcerSync(@PathVariable String villeId) {
        synchronisationService.forcerSynchronisation(villeId);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/sync-all")
    public ResponseEntity<java.util.Map<String, Object>> syncAll() {
        // Trigger sync for all active configurations, continue on failure
        List<java.util.Map<String, Object>> results = new java.util.ArrayList<>();
        
        configService.getAll().stream()
                .filter(ConfigurationSynchronisationResponse::getActive)
                .forEach(config -> {
                    try {
                        synchronisationService.forcerSynchronisation(config.getVilleId());
                        results.add(java.util.Map.of(
                            "villeId", config.getVilleId(),
                            "status", "success"
                        ));
                    } catch (Exception e) {
                        results.add(java.util.Map.of(
                            "villeId", config.getVilleId(),
                            "status", "error",
                            "message", e.getMessage()
                        ));
                    }
                });
        
        long successCount = results.stream()
                .filter(r -> "success".equals(r.get("status")))
                .count();
        
        return ResponseEntity.ok(java.util.Map.of(
            "total", results.size(),
            "success", successCount,
            "failed", results.size() - successCount,
            "results", results
        ));
    }

    // ═══════════════════════════════════════════════════════════════
    // FORECASTS - HORAIRES
    // ═══════════════════════════════════════════════════════════════

    @PostMapping("/forecasts/horaires")
    public ResponseEntity<PrevisionHoraireResponse> creerHoraire(
            @Valid @RequestBody PrevisionHoraireRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        String adminId = jwt != null ? jwt.getSubject() : "anonymous";
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(horaireService.creerManuelle(request, adminId));
    }

    @GetMapping("/forecasts/horaires")
    public ResponseEntity<List<PrevisionHoraireResponse>> listerHoraires(
            @RequestParam(required = false) String villeId) {
        if (villeId != null) {
            return ResponseEntity.ok(horaireService.getByVilleId(villeId));
        }
        return ResponseEntity.ok(horaireService.getAll());
    }

    @GetMapping("/forecasts/horaires/{id}")
    public ResponseEntity<PrevisionHoraireResponse> getHoraire(@PathVariable String id) {
        return ResponseEntity.ok(horaireService.getById(id));
    }

    @PutMapping("/forecasts/horaires/{id}")
    public ResponseEntity<PrevisionHoraireResponse> corrigerHoraire(
            @PathVariable String id,
            @Valid @RequestBody PrevisionHoraireRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        String adminId = jwt != null ? jwt.getSubject() : "anonymous";
        return ResponseEntity.ok(horaireService.corriger(id, request, adminId));
    }

    @DeleteMapping("/forecasts/horaires/{id}")
    public ResponseEntity<Void> supprimerHoraire(@PathVariable String id) {
        horaireService.supprimer(id);
        return ResponseEntity.noContent().build();
    }

    // ═══════════════════════════════════════════════════════════════
    // FORECASTS - QUOTIDIENNES
    // ═══════════════════════════════════════════════════════════════

    @PostMapping("/forecasts/quotidiennes")
    public ResponseEntity<PrevisionQuotidienneResponse> creerQuotidienne(
            @Valid @RequestBody PrevisionQuotidienneRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        String adminId = jwt != null ? jwt.getSubject() : "anonymous";
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(quotidienneService.creerManuelle(request, adminId));
    }

    @GetMapping("/forecasts/quotidiennes")
    public ResponseEntity<List<PrevisionQuotidienneResponse>> listerQuotidiennes(
            @RequestParam(required = false) String villeId) {
        if (villeId != null) {
            return ResponseEntity.ok(quotidienneService.getByVilleId(villeId));
        }
        return ResponseEntity.ok(quotidienneService.getAll());
    }

    @GetMapping("/forecasts/quotidiennes/{id}")
    public ResponseEntity<PrevisionQuotidienneResponse> getQuotidienne(@PathVariable String id) {
        return ResponseEntity.ok(quotidienneService.getById(id));
    }

    @PutMapping("/forecasts/quotidiennes/{id}")
    public ResponseEntity<PrevisionQuotidienneResponse> corrigerQuotidienne(
            @PathVariable String id,
            @Valid @RequestBody PrevisionQuotidienneRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        String adminId = jwt != null ? jwt.getSubject() : "anonymous";
        return ResponseEntity.ok(quotidienneService.corriger(id, request, adminId));
    }

    @DeleteMapping("/forecasts/quotidiennes/{id}")
    public ResponseEntity<Void> supprimerQuotidienne(@PathVariable String id) {
        quotidienneService.supprimer(id);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/forecasts/villes/{villeId}")
    public ResponseEntity<Void> purgerVille(@PathVariable String villeId) {
        horaireService.purgerParVille(villeId);
        quotidienneService.purgerParVille(villeId);
        return ResponseEntity.noContent().build();
    }
}
