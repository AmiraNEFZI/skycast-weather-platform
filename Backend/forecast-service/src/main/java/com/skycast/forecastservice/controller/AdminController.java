package com.skycast.forecastservice.controller;

import com.skycast.forecastservice.dto.request.ConfigurationSynchronisationRequest;
import com.skycast.forecastservice.dto.request.PrevisionHoraireRequest;
import com.skycast.forecastservice.dto.request.PrevisionQuotidienneRequest;
import com.skycast.forecastservice.dto.response.ConfigurationSynchronisationResponse;
import com.skycast.forecastservice.dto.response.PrevisionHoraireResponse;
import com.skycast.forecastservice.dto.response.PrevisionQuotidienneResponse;
import com.skycast.forecastservice.service.ConfigurationSynchronisationService;
import com.skycast.forecastservice.service.PrevisionHoraireService;
import com.skycast.forecastservice.service.PrevisionQuotidienneService;
import com.skycast.forecastservice.service.SynchronisationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Routes administrateur (rôle ADMIN).
 *
 * Configurations de synchronisation :
 *   POST   /api/admin/sync-configs
 *   GET    /api/admin/sync-configs
 *   GET    /api/admin/sync-configs/{id}
 *   PUT    /api/admin/sync-configs/{id}
 *   DELETE /api/admin/sync-configs/{id}
 *
 * Synchronisation forcée :
 *   POST   /api/admin/sync/{villeId}
 *
 * Prévisions ({type} = horaires | quotidiennes) :
 *   POST   /api/admin/forecasts/{type}
 *   GET    /api/admin/forecasts/{type}?villeId=
 *   GET    /api/admin/forecasts/{type}/{id}
 *   PUT    /api/admin/forecasts/{type}/{id}
 *   DELETE /api/admin/forecasts/{type}/{id}
 *   DELETE /api/admin/forecasts/villes/{villeId}
 */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final ConfigurationSynchronisationService configService;
    private final PrevisionHoraireService horaireService;
    private final PrevisionQuotidienneService quotidienneService;
    private final SynchronisationService synchronisationService;

    // ════════════════════════════════════════════════════════════════════════
    // Configurations de synchronisation
    // ════════════════════════════════════════════════════════════════════════

    @PostMapping("/sync-configs")
    public ResponseEntity<ConfigurationSynchronisationResponse> creerConfig(
            @Valid @RequestBody ConfigurationSynchronisationRequest request,
            @AuthenticationPrincipal Jwt jwt) {

        String adminId = (jwt != null) ? jwt.getSubject() : "anonymous-admin";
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

        String adminId = (jwt != null) ? jwt.getSubject() : "anonymous-admin";
        return ResponseEntity.ok(configService.modifier(id, request, adminId));
    }

    @DeleteMapping("/sync-configs/{id}")
    public ResponseEntity<Void> supprimerConfig(@PathVariable String id) {
        configService.supprimer(id);
        return ResponseEntity.noContent().build();
    }

    // ════════════════════════════════════════════════════════════════════════
    // Synchronisation forcée
    // ════════════════════════════════════════════════════════════════════════

    @PostMapping("/sync/{villeId}")
    public ResponseEntity<Void> forcerSync(@PathVariable String villeId) {
        synchronisationService.forcerSynchronisation(villeId);
        return ResponseEntity.ok().build();
    }

    // ════════════════════════════════════════════════════════════════════════
    // Prévisions – routes partagées par type (horaires / quotidiennes)
    // ════════════════════════════════════════════════════════════════════════

    /** Créer une prévision manuelle */
    @PostMapping("/forecasts/{type}")
    public ResponseEntity<?> creerPrevision(
            @PathVariable String type,
            @RequestBody String body,
            @AuthenticationPrincipal Jwt jwt) {
        // Délégué aux méthodes typées ci-dessous via le routage REST
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Utilisez /forecasts/horaires ou /forecasts/quotidiennes");
    }

    // ── Horaires ─────────────────────────────────────────────────────────────

    @PostMapping("/forecasts/horaires")
    public ResponseEntity<PrevisionHoraireResponse> creerHoraire(
            @Valid @RequestBody PrevisionHoraireRequest request,
            @AuthenticationPrincipal Jwt jwt) {

        String adminId = (jwt != null) ? jwt.getSubject() : "anonymous-admin";
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(horaireService.creerManuelle(request, adminId));
    }

    @GetMapping("/forecasts/horaires")
    public ResponseEntity<List<PrevisionHoraireResponse>> listerHoraires(
            @RequestParam(required = false) String villeId) {

        if (villeId != null) {
            return ResponseEntity.ok(horaireService.getByVilleId(villeId));
        }
        // Sans filtre : toutes les prévisions (admin uniquement)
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

        String adminId = (jwt != null) ? jwt.getSubject() : "anonymous-admin";
        return ResponseEntity.ok(horaireService.corriger(id, request, adminId));
    }

    @DeleteMapping("/forecasts/horaires/{id}")
    public ResponseEntity<Void> supprimerHoraire(@PathVariable String id) {
        horaireService.supprimer(id);
        return ResponseEntity.noContent().build();
    }

    // ── Quotidiennes ──────────────────────────────────────────────────────────

    @PostMapping("/forecasts/quotidiennes")
    public ResponseEntity<PrevisionQuotidienneResponse> creerQuotidienne(
            @Valid @RequestBody PrevisionQuotidienneRequest request,
            @AuthenticationPrincipal Jwt jwt) {

        String adminId = (jwt != null) ? jwt.getSubject() : "anonymous-admin";
        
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

        String adminId = (jwt != null) ? jwt.getSubject() : "anonymous-admin";
        return ResponseEntity.ok(quotidienneService.corriger(id, request, adminId));
    }

    @DeleteMapping("/forecasts/quotidiennes/{id}")
    public ResponseEntity<Void> supprimerQuotidienne(@PathVariable String id) {
        quotidienneService.supprimer(id);
        return ResponseEntity.noContent().build();
    }

    // ── Purge par ville (horaires + quotidiennes) ─────────────────────────────

    @DeleteMapping("/forecasts/villes/{villeId}")
    public ResponseEntity<Void> purgerVille(@PathVariable String villeId) {
        horaireService.purgerParVille(villeId);
        quotidienneService.purgerParVille(villeId);
        return ResponseEntity.noContent().build();
    }
}
