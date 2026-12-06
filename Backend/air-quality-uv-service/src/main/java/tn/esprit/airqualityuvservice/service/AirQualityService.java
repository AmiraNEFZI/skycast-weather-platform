package tn.esprit.airqualityuvservice.service;

import org.springframework.stereotype.Service;
import tn.esprit.airqualityuvservice.model.ReleveAirQualityUV;
import tn.esprit.airqualityuvservice.repository.AirQualityRepository;
import tn.esprit.airqualityuvservice.dto.ReleveRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import java.util.List;
import java.util.Optional;

@Service
public class AirQualityService {

    private final AirQualityRepository repository;

    public AirQualityService(AirQualityRepository repository) {
        this.repository = repository;
    }

    public Optional<ReleveAirQualityUV> getCurrent(Integer villeId) {

        validateVilleId(villeId);

        return repository.findLatestByVilleId(villeId);
    }

    public List<ReleveAirQualityUV> getHistory(
            Integer villeId, int hours) {

        validateVilleId(villeId);

        if (hours <= 0 || hours > 720) {
            throw new IllegalArgumentException(
                    "La periode doit etre comprise entre 1 et 720 heures."
            );
        }

        return repository.findHistoryByVilleId(villeId, hours);
    }

    public Optional<Double> getAverageAqi(Integer villeId) {

        validateVilleId(villeId);

        return repository.calculateAverageAqi(villeId);
    }

    private void validateVilleId(Integer villeId) {

        if (villeId == null || villeId <= 0) {
            throw new IllegalArgumentException(
                    "L'identifiant de la ville doit etre positif."
            );
        }
    }

    public ReleveAirQualityUV createReleve(ReleveRequest request) {

        validateVilleId(request.getVilleId());

        // Vérifier la période de rétention
        if (request.getTimestamp().isBefore(
                Instant.now().minus(30, ChronoUnit.DAYS))) {

            throw new IllegalArgumentException(
                    "Le releve ne peut pas dater de plus de 30 jours"
            );
        }

        // Vérifier si le relevé existe déjà
        if (repository.findByVilleIdAndTimestamp(
                request.getVilleId(),
                request.getTimestamp()).isPresent()) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Ce releve existe deja"
            );
        }

        // Transformer le DTO en modèle métier
        ReleveAirQualityUV releve =
                ReleveAirQualityUV.builder()
                        .villeId(request.getVilleId())
                        .timestamp(request.getTimestamp())
                        .usAqi(request.getUsAqi())
                        .pm25(request.getPm25())
                        .pm10(request.getPm10())
                        .uvIndex(request.getUvIndex())
                        .source("MANUAL")
                        .build();

        repository.save(releve);

        return releve;
    }

    public ReleveAirQualityUV updateReleve(
            Integer villeId,
            Instant timestamp,
            ReleveRequest request) {

        validateVilleId(villeId);

        // Verifier la coherence entre URL et JSON
        if (!villeId.equals(request.getVilleId())
                || !timestamp.equals(request.getTimestamp())) {

            throw new IllegalArgumentException(
                    "Les identifiants du releve ne correspondent pas"
            );
        }

        // Rechercher le releve existant
        ReleveAirQualityUV releve =
                repository.findByVilleIdAndTimestamp(
                                villeId, timestamp)
                        .orElseThrow(() ->
                                new ResponseStatusException(
                                        HttpStatus.NOT_FOUND,
                                        "Releve introuvable"
                                )
                        );

        // Modifier les mesures
        releve.setUsAqi(request.getUsAqi());
        releve.setPm25(request.getPm25());
        releve.setPm10(request.getPm10());
        releve.setUvIndex(request.getUvIndex());

        releve.setSource("MANUAL");

        repository.update(releve);

        return releve;
    }

    public void deleteReleve(Integer villeId, Instant timestamp) {

        validateVilleId(villeId);

        if (repository.findByVilleIdAndTimestamp(
                villeId, timestamp).isEmpty()) {

            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Releve introuvable"
            );
        }

        repository.delete(villeId, timestamp);
    }
}