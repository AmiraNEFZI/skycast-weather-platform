package tn.esprit.weatherhistory.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.esprit.weatherhistory.dto.*;
import tn.esprit.weatherhistory.service.AnalysisService;
import tn.esprit.weatherhistory.service.ImportService;
import tn.esprit.weatherhistory.service.ObservationService;

import java.time.LocalDate;
import java.util.Map;

/**
 * Contrôleur REST pour les observations météorologiques historiques
 * Préfixe : /api/history
 */
@RestController
@RequestMapping("/api/history")
@RequiredArgsConstructor
public class ObservationController {

    private final ObservationService observationService;
    private final ImportService importService;
    private final AnalysisService analysisService;

    // ==================== CRUD ====================

    @PostMapping("/observations")
    public ResponseEntity<ObservationResponse> create(@Valid @RequestBody ObservationRequest request) {
        ObservationResponse response = observationService.create(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/observations/{id}")
    public ResponseEntity<ObservationResponse> getById(@PathVariable Long id) {
        return ResponseEntity.ok(observationService.getById(id));
    }

    @GetMapping("/observations")
    public ResponseEntity<Page<ObservationResponse>> getAll(
            @RequestParam(required = false) String villeId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        
        return ResponseEntity.ok(observationService.getAll(villeId, from, to, page, size));
    }

    @PutMapping("/observations/{id}")
    public ResponseEntity<ObservationResponse> update(
            @PathVariable Long id, @Valid @RequestBody ObservationRequest request) {
        return ResponseEntity.ok(observationService.update(id, request));
    }

    @DeleteMapping("/observations/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        observationService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/observations")
    public ResponseEntity<Map<String, Object>> deleteByVilleId(@RequestParam String villeId) {
        int count = observationService.deleteByVilleId(villeId);
        return ResponseEntity.ok(Map.of("villeId", villeId, "nbSupprimees", count));
    }

    // ==================== IMPORT ====================

    @PostMapping("/import")
    public ResponseEntity<ImportResponse> importHistoricalData(@Valid @RequestBody ImportRequest request) {
        ImportResponse response = importService.importHistoricalData(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    // ==================== ANALYSE ====================

    @GetMapping("/cities/{villeId}/temperatures")
    public ResponseEntity<TemperatureSerieResponse> getTemperatures(
            @PathVariable String villeId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ResponseEntity.ok(observationService.getTemperatures(villeId, from, to));
    }

    @GetMapping("/cities/{villeId}/rain")
    public ResponseEntity<PluieSerieResponse> getRain(
            @PathVariable String villeId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ResponseEntity.ok(observationService.getPluie(villeId, from, to));
    }

    @GetMapping("/cities/{villeId}/wind")
    public ResponseEntity<VentSerieResponse> getWind(
            @PathVariable String villeId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ResponseEntity.ok(observationService.getVent(villeId, from, to));
    }

    @GetMapping("/cities/{villeId}/stats")
    public ResponseEntity<StatistiquesResponse> getStats(
            @PathVariable String villeId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ResponseEntity.ok(analysisService.getStatistiques(villeId, from, to));
    }

    @GetMapping("/cities/{villeId}/compare")
    public ResponseEntity<ComparaisonPeriodesResponse> compare(
            @PathVariable String villeId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate periodAFrom,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate periodATo,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate periodBFrom,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate periodBTo) {
        return ResponseEntity.ok(analysisService.comparerPeriodes(
                villeId, periodAFrom, periodATo, periodBFrom, periodBTo));
    }

    @GetMapping("/cities/{villeId}/vs-current")
    public ResponseEntity<VsCurrentResponse> vsCurrentWeather(@PathVariable String villeId) {
        return ResponseEntity.ok(analysisService.comparerAvecActuel(villeId));
    }
}
