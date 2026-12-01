package com.skycast.forecastservice.controller;

import com.skycast.forecastservice.dto.request.ActivitePlanifieeRequest;
import com.skycast.forecastservice.dto.response.ActivitePlanifieeResponse;
import com.skycast.forecastservice.service.ActivitePlanifieeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/activities")
@RequiredArgsConstructor
@Tag(name = "Activities", description = "Gestion des activités planifiées")
public class ActiviteController {

    private final ActivitePlanifieeService service;

    @Operation(summary = "Créer une activité planifiée")
    @PostMapping
    public ResponseEntity<ActivitePlanifieeResponse> creer(
            @Valid @RequestBody ActivitePlanifieeRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        String auteurId = jwt != null ? jwt.getSubject() : "dev-user";
        return ResponseEntity.status(HttpStatus.CREATED).body(service.creer(request, auteurId));
    }

    @Operation(summary = "Lister mes activités")
    @GetMapping("/mes")
    public ResponseEntity<List<ActivitePlanifieeResponse>> getMesActivites(
            @AuthenticationPrincipal Jwt jwt) {
        String auteurId = jwt != null ? jwt.getSubject() : "dev-user";
        return ResponseEntity.ok(service.getMesActivites(auteurId));
    }

    @Operation(summary = "Consulter une activité par ID")
    @GetMapping("/{id}")
    public ResponseEntity<ActivitePlanifieeResponse> getById(
            @PathVariable String id,
            @AuthenticationPrincipal Jwt jwt) {
        String auteurId = jwt != null ? jwt.getSubject() : "dev-user";
        return ResponseEntity.ok(service.getById(id, auteurId));
    }

    @Operation(summary = "Modifier une activité")
    @PutMapping("/{id}")
    public ResponseEntity<ActivitePlanifieeResponse> modifier(
            @PathVariable String id,
            @Valid @RequestBody ActivitePlanifieeRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        String auteurId = jwt != null ? jwt.getSubject() : "dev-user";
        return ResponseEntity.ok(service.modifier(id, request, auteurId));
    }

    @Operation(summary = "Supprimer une activité")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> supprimer(
            @PathVariable String id,
            @AuthenticationPrincipal Jwt jwt) {
        String auteurId = jwt != null ? jwt.getSubject() : "dev-user";
        service.supprimer(id, auteurId);
        return ResponseEntity.noContent().build();
    }
}
