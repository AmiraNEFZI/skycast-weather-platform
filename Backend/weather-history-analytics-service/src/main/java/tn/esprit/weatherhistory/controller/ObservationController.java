package tn.esprit.weatherhistory.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.esprit.weatherhistory.dto.*;
import tn.esprit.weatherhistory.entity.ImportLog.StatutImport;
import tn.esprit.weatherhistory.service.AnalysisService;
import tn.esprit.weatherhistory.service.CurrentWeatherSnapshotService;
import tn.esprit.weatherhistory.service.ImportService;
import tn.esprit.weatherhistory.service.ObservationService;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Map;

/**
 * Contrôleur REST pour les observations météorologiques historiques.
 * Préfixe : /api/history
 */
@RestController
@RequestMapping("/api/history")
@RequiredArgsConstructor
public class ObservationController {

    private final ObservationService observationService;
    private final ImportService importService;
    private final AnalysisService analysisService;
    private final CurrentWeatherSnapshotService currentWeatherSnapshotService;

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

    /**
     * Journal paginé des imports Open-Meteo (audit et diagnostic).
     * from/to filtrent les imports dont la période couverte chevauche [from, to].
     */
    @GetMapping("/imports")
    public ResponseEntity<Page<ImportLogResponse>> getImportLogs(
            @RequestParam(required = false) String villeId,
            @RequestParam(required = false) StatutImport statut,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(importService.getImportLogs(villeId, statut, from, to, page, size));
    }

    @GetMapping("/imports/{id}")
    public ResponseEntity<ImportLogResponse> getImportLog(@PathVariable Long id) {
        return ResponseEntity.ok(importService.getImportLog(id));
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

    /**
     * Évolution agrégée par jour, semaine ISO ou mois.
     */
    @GetMapping("/cities/{villeId}/evolution")
    public ResponseEntity<EvolutionResponse> getEvolution(
            @PathVariable String villeId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "MONTH") EvolutionResponse.Granularite granularite) {
        return ResponseEntity.ok(analysisService.getEvolution(villeId, from, to, granularite));
    }

    /**
     * Normales mensuelles (climatologie) sur une période.
     */
    @GetMapping("/cities/{villeId}/climate-normals")
    public ResponseEntity<ClimatologieMensuelleResponse> getClimateNormals(
            @PathVariable String villeId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ResponseEntity.ok(analysisService.getClimatologie(villeId, from, to));
    }

    /**
     * Records climatiques absolus sur tout l'historique disponible.
     */
    @GetMapping("/cities/{villeId}/records")
    public ResponseEntity<RecordsClimatiquesResponse> getRecords(@PathVariable String villeId) {
        return ResponseEntity.ok(analysisService.getRecords(villeId));
    }

    /**
     * Indicateurs agro-climatiques sur une période.
     */
    @GetMapping("/cities/{villeId}/indicators")
    public ResponseEntity<IndicateursClimatiquesResponse> getIndicators(
            @PathVariable String villeId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ResponseEntity.ok(analysisService.getIndicateurs(villeId, from, to));
    }

    /**
     * Export CSV de l'historique d'une ville (from/to optionnels).
     */
    @GetMapping(value = "/cities/{villeId}/export.csv", produces = "text/csv")
    public ResponseEntity<byte[]> exportCsv(
            @PathVariable String villeId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        String csv = observationService.exporterCsv(villeId, from, to);
        String villeFichier = villeId.replaceAll("[^a-zA-Z0-9._-]", "_");
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename("historique-" + villeFichier + ".csv", StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(csv.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Capture la météo actuelle de MS3 comme observation du jour (rafraîchit min/max
     * pour les observations de source MS3, refuse d'écraser une autre source).
     */
    @PostMapping("/cities/{villeId}/sync-current")
    public ResponseEntity<ObservationResponse> syncCurrent(@PathVariable String villeId) {
        return ResponseEntity.ok(currentWeatherSnapshotService.synchroniserJourCourant(villeId));
    }
}
