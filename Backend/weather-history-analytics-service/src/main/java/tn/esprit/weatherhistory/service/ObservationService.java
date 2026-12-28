package tn.esprit.weatherhistory.service;

import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.weatherhistory.dto.*;
import tn.esprit.weatherhistory.entity.ObservationMeteo;
import tn.esprit.weatherhistory.exception.ConflitException;
import tn.esprit.weatherhistory.exception.ResourceNotFoundException;
import tn.esprit.weatherhistory.repository.ObservationMeteoRepository;

import java.time.LocalDate;
import java.util.*;

/**
 * Service métier pour les observations météorologiques
 * CRUD + méthodes d'analyse climatique
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ObservationService {

    private final ObservationMeteoRepository repository;

    // ==================== CRUD ====================

    @Transactional
    public ObservationResponse create(ObservationRequest request) {
        // Validation métier
        if (!request.isTemperatureCoherent()) {
            throw new IllegalArgumentException(
                    "Température minimale doit être <= température maximale");
        }

        // Vérifier doublon
        if (repository.existsByVilleIdAndDateObservation(
                request.villeId(), request.dateObservation())) {
            throw new ConflitException(
                    String.format("Une observation existe déjà pour ville '%s' et date %s",
                                  request.villeId(), request.dateObservation()));
        }

        ObservationMeteo entity = toEntity(request);
        ObservationMeteo saved = repository.save(entity);

        log.info("Observation créée : id={}, ville={}, date={}",
                 saved.getId(), saved.getVilleId(), saved.getDateObservation());

        return ObservationResponse.fromEntity(saved);
    }

    @Transactional(readOnly = true)
    public ObservationResponse getById(Long id) {
        ObservationMeteo entity = repository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.observation(id));
        return ObservationResponse.fromEntity(entity);
    }

    @Transactional(readOnly = true)
    public Page<ObservationResponse> getAll(
            String villeId, LocalDate from, LocalDate to, int page, int size) {

        Pageable pageable = PageRequest.of(page, size, Sort.by("dateObservation").descending());

        Specification<ObservationMeteo> specification = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (villeId != null && !villeId.isBlank()) {
                predicates.add(cb.equal(root.get("villeId"), villeId));
            }
            if (from != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("dateObservation"), from));
            }
            if (to != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("dateObservation"), to));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<ObservationMeteo> entities = repository.findAll(specification, pageable);

        return entities.map(ObservationResponse::fromEntity);
    }

    @Transactional
    public ObservationResponse update(Long id, ObservationRequest request) {
        ObservationMeteo entity = repository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.observation(id));

        // Validation métier
        if (!request.isTemperatureCoherent()) {
            throw new IllegalArgumentException(
                    "Température minimale doit être <= température maximale");
        }

        // Un changement de ville/date ne doit pas créer de doublon
        repository.findByVilleIdAndDateObservation(request.villeId(), request.dateObservation())
                .filter(autre -> !autre.getId().equals(id))
                .ifPresent(autre -> {
                    throw new ConflitException(String.format(
                            "Une observation existe déjà pour ville '%s' et date %s",
                            request.villeId(), request.dateObservation()));
                });

        // Mise à jour
        entity.setVilleId(request.villeId());
        entity.setVilleNom(request.villeNom());
        entity.setDateObservation(request.dateObservation());
        entity.setTempMin(request.tempMin());
        entity.setTempMax(request.tempMax());
        entity.setTempMoy(request.tempMoy());
        entity.setPrecipitationMm(request.precipitationMm());
        entity.setVentMaxKmh(request.ventMaxKmh());
        entity.setHumiditePct(request.humiditePct());
        entity.setSource(request.source());

        ObservationMeteo updated = repository.save(entity);

        log.info("Observation modifiée : id={}", id);

        return ObservationResponse.fromEntity(updated);
    }

    @Transactional
    public void delete(Long id) {
        if (!repository.existsById(id)) {
            throw ResourceNotFoundException.observation(id);
        }
        repository.deleteById(id);
        log.info("Observation supprimée : id={}", id);
    }

    @Transactional
    public int deleteByVilleId(String villeId) {
        int count = repository.deleteByVilleId(villeId);
        log.info("Suppression de {} observations pour ville '{}'", count, villeId);
        return count;
    }

    // ==================== ANALYSE ====================

    @Transactional(readOnly = true)
    public TemperatureSerieResponse getTemperatures(String villeId, LocalDate from, LocalDate to) {
        List<ObservationMeteo> observations = repository
                .findByVilleIdAndDateObservationBetweenOrderByDateObservationAsc(villeId, from, to);

        if (observations.isEmpty()) {
            throw ResourceNotFoundException.ville(villeId);
        }

        List<TemperatureSerieResponse.PointTemperature> serie = observations.stream()
                .map(o -> new TemperatureSerieResponse.PointTemperature(
                        o.getDateObservation(), o.getTempMin(), o.getTempMax(), o.getTempMoy()))
                .toList();

        return new TemperatureSerieResponse(
                villeId, observations.get(0).getVilleNom(), from, to, serie);
    }

    @Transactional(readOnly = true)
    public PluieSerieResponse getPluie(String villeId, LocalDate from, LocalDate to) {
        List<ObservationMeteo> observations = repository
                .findByVilleIdAndDateObservationBetweenOrderByDateObservationAsc(villeId, from, to);

        if (observations.isEmpty()) {
            throw ResourceNotFoundException.ville(villeId);
        }

        List<PluieSerieResponse.PointPluie> serie = observations.stream()
                .map(o -> new PluieSerieResponse.PointPluie(
                        o.getDateObservation(), o.getPrecipitationMm()))
                .toList();

        double cumul = observations.stream()
                .mapToDouble(o -> o.getPrecipitationMm() != null ? o.getPrecipitationMm() : 0.0)
                .sum();

        int nbJoursPluie = (int) observations.stream()
                .filter(o -> o.getPrecipitationMm() != null && o.getPrecipitationMm() > 0)
                .count();

        return new PluieSerieResponse(
                villeId, observations.get(0).getVilleNom(), from, to, cumul, nbJoursPluie, serie);
    }

    @Transactional(readOnly = true)
    public VentSerieResponse getVent(String villeId, LocalDate from, LocalDate to) {
        List<ObservationMeteo> observations = repository
                .findByVilleIdAndDateObservationBetweenOrderByDateObservationAsc(villeId, from, to);

        if (observations.isEmpty()) {
            throw ResourceNotFoundException.ville(villeId);
        }

        List<VentSerieResponse.PointVent> serie = observations.stream()
                .map(o -> new VentSerieResponse.PointVent(
                        o.getDateObservation(), o.getVentMaxKmh()))
                .toList();

        double ventMax = observations.stream()
                .mapToDouble(o -> o.getVentMaxKmh() != null ? o.getVentMaxKmh() : 0.0)
                .max()
                .orElse(0.0);

        return new VentSerieResponse(
                villeId, observations.get(0).getVilleNom(), from, to, ventMax, serie);
    }

    /**
     * Export CSV de l'historique d'une ville (UTF-8, séparateur virgule, RFC 4180).
     * Les bornes from/to sont optionnelles ; sans borne, tout l'historique est exporté.
     */
    @Transactional(readOnly = true)
    public String exporterCsv(String villeId, LocalDate from, LocalDate to) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new IllegalArgumentException("La date de début doit être <= date de fin");
        }
        List<ObservationMeteo> observations = repository.findByVilleIdOrderByDateObservationAsc(villeId).stream()
                .filter(o -> from == null || !o.getDateObservation().isBefore(from))
                .filter(o -> to == null || !o.getDateObservation().isAfter(to))
                .toList();
        if (observations.isEmpty()) {
            throw ResourceNotFoundException.ville(villeId);
        }

        StringBuilder csv = new StringBuilder(
                "date_observation,ville_id,ville_nom,temp_min_c,temp_max_c,temp_moy_c,"
                        + "precipitation_mm,vent_max_kmh,humidite_pct,source\r\n");
        for (ObservationMeteo o : observations) {
            csv.append(o.getDateObservation()).append(',')
                    .append(champCsv(o.getVilleId())).append(',')
                    .append(champCsv(o.getVilleNom())).append(',')
                    .append(champCsv(o.getTempMin())).append(',')
                    .append(champCsv(o.getTempMax())).append(',')
                    .append(champCsv(o.getTempMoy())).append(',')
                    .append(champCsv(o.getPrecipitationMm())).append(',')
                    .append(champCsv(o.getVentMaxKmh())).append(',')
                    .append(champCsv(o.getHumiditePct())).append(',')
                    .append(o.getSource() != null ? o.getSource().name() : "")
                    .append("\r\n");
        }
        return csv.toString();
    }

    private static String champCsv(Object valeur) {
        if (valeur == null) {
            return "";
        }
        String texte = valeur instanceof Double d ? Double.toString(d) : valeur.toString();
        if (texte.contains(",") || texte.contains("\"") || texte.contains("\n") || texte.contains("\r")) {
            return "\"" + texte.replace("\"", "\"\"") + "\"";
        }
        return texte;
    }

    private ObservationMeteo toEntity(ObservationRequest request) {
        ObservationMeteo entity = new ObservationMeteo();
        entity.setVilleId(request.villeId());
        entity.setVilleNom(request.villeNom());
        entity.setDateObservation(request.dateObservation());
        entity.setTempMin(request.tempMin());
        entity.setTempMax(request.tempMax());
        entity.setTempMoy(request.tempMoy());
        entity.setPrecipitationMm(request.precipitationMm());
        entity.setVentMaxKmh(request.ventMaxKmh());
        entity.setHumiditePct(request.humiditePct());
        entity.setSource(request.source());
        return entity;
    }
}
