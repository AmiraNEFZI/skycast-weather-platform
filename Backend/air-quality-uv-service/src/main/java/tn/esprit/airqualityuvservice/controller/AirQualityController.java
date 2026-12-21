package tn.esprit.airqualityuvservice.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import tn.esprit.airqualityuvservice.dto.ReleveRequest;
import tn.esprit.airqualityuvservice.model.ReleveAirQualityUV;
import tn.esprit.airqualityuvservice.service.AirQualityService;
import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/air-quality")
public class AirQualityController {

    private final AirQualityService service;

    public AirQualityController(AirQualityService service) {
        this.service = service;
    }

    @GetMapping("/current/{villeId}")
    public ResponseEntity<ReleveAirQualityUV> getCurrent(
            @PathVariable Integer villeId) {

        return service.getCurrent(villeId)
                .map(ResponseEntity::ok)
                .orElseGet(() ->
                        ResponseEntity.notFound().build());
    }

    @GetMapping("/history/{villeId}")
    public ResponseEntity<List<ReleveAirQualityUV>> getHistory(
            @PathVariable Integer villeId,
            @RequestParam(defaultValue = "24") int hours) {

        return ResponseEntity.ok(
                service.getHistory(villeId, hours)
        );
    }

    @GetMapping("/average/{villeId}")
    public ResponseEntity<Double> getAverageAqi(
            @PathVariable Integer villeId) {

        return service.getAverageAqi(villeId)
                .map(ResponseEntity::ok)
                .orElseGet(() ->
                        ResponseEntity.notFound().build());
    }

    @PostMapping("/releves")
    public ResponseEntity<ReleveAirQualityUV> createReleve(
            @Valid @RequestBody ReleveRequest request) {

        ReleveAirQualityUV releve =
                service.createReleve(request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(releve);
    }

    @PutMapping("/releves/{villeId}/{timestamp}")
    public ResponseEntity<ReleveAirQualityUV> updateReleve(
            @PathVariable Integer villeId,
            @PathVariable Instant timestamp,
            @Valid @RequestBody ReleveRequest request) {

        return ResponseEntity.ok(
                service.updateReleve(villeId, timestamp, request)
        );
    }

    @PostMapping("/sync/{villeId}")
    public ResponseEntity<ReleveAirQualityUV> sync(
            @PathVariable Integer villeId,
            @RequestParam double latitude,
            @RequestParam double longitude) {

        return ResponseEntity.ok(
                service.sync(villeId, latitude, longitude)
        );
    }

    @DeleteMapping("/releves/{villeId}/{timestamp}")
    public ResponseEntity<Void> deleteReleve(
            @PathVariable Integer villeId,
            @PathVariable Instant timestamp) {

        service.deleteReleve(villeId, timestamp);

        return ResponseEntity.noContent().build();
    }

    @GetMapping("/current/{villeId}/auto")
    public ResponseEntity<ReleveAirQualityUV> getCurrentOrSync(
            @PathVariable Integer villeId,
            @RequestParam double latitude,
            @RequestParam double longitude) {

        return ResponseEntity.ok(
                service.getCurrentOrSync(
                        villeId, latitude, longitude)
        );
    }
}