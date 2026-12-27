package tn.esprit.airqualityuvservice.controller;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import tn.esprit.airqualityuvservice.dto.ReleveRequest;
import tn.esprit.airqualityuvservice.model.ReleveAirQualityUV;
import tn.esprit.airqualityuvservice.service.AirQualityService;
import java.time.Instant;
import java.util.List;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;

@RestController
@RequestMapping("/api/air-quality")
public class AirQualityController {

    private final AirQualityService service;

    public AirQualityController(AirQualityService service) {
        this.service = service;
    }

    @GetMapping("/current/{villeId}")
    public ResponseEntity<ReleveAirQualityUV> getCurrent(
            @PathVariable Long villeId) {

        return service.getCurrent(villeId)
                .map(ResponseEntity::ok)
                .orElseGet(() ->
                        ResponseEntity.notFound().build());
    }

    @SecurityRequirement(name = "bearerAuth")
    @PostMapping("/history/{villeId}/import")
    public ResponseEntity<Integer> importHistory(
            @PathVariable Long villeId) {

        int nombreTraite = service.importHistory(villeId);
        return ResponseEntity.ok(nombreTraite);
    }

    @GetMapping("/history/{villeId}")
    public ResponseEntity<List<ReleveAirQualityUV>> getHistory(
            @PathVariable Long villeId,
            @RequestParam(defaultValue = "24") int hours) {

        return ResponseEntity.ok(
                service.getHistory(villeId, hours)
        );
    }

    @GetMapping("/average/{villeId}")
    public ResponseEntity<Double> getAverageAqi(
            @PathVariable Long villeId) {

        return service.getAverageAqi(villeId)
                .map(ResponseEntity::ok)
                .orElseGet(() ->
                        ResponseEntity.notFound().build());
    }

    @SecurityRequirement(name = "bearerAuth")
    @PostMapping("/releves")
    public ResponseEntity<ReleveAirQualityUV> createReleve(
            @Valid @RequestBody ReleveRequest request) {

        ReleveAirQualityUV releve =
                service.createReleve(request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(releve);
    }

    @SecurityRequirement(name = "bearerAuth")
    @PutMapping("/releves/{villeId}/{timestamp}")
    public ResponseEntity<ReleveAirQualityUV> updateReleve(
            @PathVariable Long villeId,
            @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant timestamp,
            @Valid @RequestBody ReleveRequest request) {

        return ResponseEntity.ok(
                service.updateReleve(villeId, timestamp, request)
        );
    }

    @SecurityRequirement(name = "bearerAuth")
    @PostMapping("/sync/{villeId}")
    public ResponseEntity<ReleveAirQualityUV> sync(
            @PathVariable Long villeId) {

        return ResponseEntity.ok(
                service.sync(villeId)
        );
    }

    @SecurityRequirement(name = "bearerAuth")
    @DeleteMapping("/releves/{villeId}/{timestamp}")
    public ResponseEntity<Void> deleteReleve(
            @PathVariable Long villeId,
            @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant timestamp) {

        service.deleteReleve(villeId, timestamp);

        return ResponseEntity.noContent().build();
    }

    @GetMapping("/current/{villeId}/auto")
    public ResponseEntity<ReleveAirQualityUV> getCurrentOrSync(
            @PathVariable Long villeId) {

        return ResponseEntity.ok(
                service.getCurrentOrSync(villeId)
        );
    }
}