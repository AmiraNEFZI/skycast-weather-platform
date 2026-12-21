package tn.esprit.airqualityuvservice.service;

import org.springframework.stereotype.Service;
import tn.esprit.airqualityuvservice.model.ReleveAirQualityUV;
import tn.esprit.airqualityuvservice.repository.AirQualityRepository;
import tn.esprit.airqualityuvservice.dto.ReleveRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.client.RestClientException;
import tn.esprit.airqualityuvservice.client.OpenMeteoClient;
import tn.esprit.airqualityuvservice.client.dto.OpenMeteoResponse;
import tn.esprit.airqualityuvservice.mapper.AirQualityMapper;
import java.util.List;
import java.util.Optional;

@Service
public class AirQualityService {

    private final AirQualityRepository repository;
    private final OpenMeteoClient openMeteoClient;
    private final AirQualityMapper mapper;

    @Value("${air-quality.cache.ttl-minutes}")
    private long cacheTtlMinutes;

    public AirQualityService(
            AirQualityRepository repository,
            OpenMeteoClient openMeteoClient,
            AirQualityMapper mapper) {

        this.repository = repository;
        this.openMeteoClient = openMeteoClient;
        this.mapper = mapper;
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

    private boolean isFresh(ReleveAirQualityUV releve) {

        Instant now = Instant.now();

        Instant limite = now.minus(
                cacheTtlMinutes, ChronoUnit.MINUTES);

        return releve.getTimestamp() != null
                && !releve.getTimestamp().isAfter(now)
                && releve.getTimestamp().isAfter(limite);
    }
    public ReleveAirQualityUV getCurrentOrSync(
            Integer villeId,
            double latitude,
            double longitude) {

        validateVilleId(villeId);

        Optional<ReleveAirQualityUV> dernierReleve =
                repository.findLatestByVilleId(villeId);

        // Cache HIT
        if (dernierReleve.isPresent()
                && isFresh(dernierReleve.get())) {

            System.out.println("CACHE HIT");

            return dernierReleve.get();
        }

        // Cache MISS ou expire
        System.out.println("CACHE MISS - Synchronisation");

        try {

            return sync(villeId, latitude, longitude);

        } catch (ResponseStatusException e) {

            if (e.getStatusCode().value() == 503
                    && dernierReleve.isPresent()) {

                System.out.println(
                        "FALLBACK - Retour du dernier releve disponible"
                );

                return dernierReleve.get();
            }

            throw e;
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

    public ReleveAirQualityUV sync(
            Integer villeId,
            double latitude,
            double longitude) {

        validateVilleId(villeId);

        if (!Double.isFinite(latitude)
                || latitude < -90 || latitude > 90) {

            throw new IllegalArgumentException(
                    "Latitude invalide");
        }

        if (!Double.isFinite(longitude)
                || longitude < -180 || longitude > 180) {

            throw new IllegalArgumentException(
                    "Longitude invalide");
        }

        // 1. Recuperer les donnees depuis Open-Meteo
        OpenMeteoResponse response;

        try {
            response = openMeteoClient.getCurrentAirQuality(
                    latitude, longitude);

        } catch (RestClientException e) {

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Open-Meteo est temporairement indisponible",
                    e
            );
        }

        // 2. Transformer le DTO en modele metier
        ReleveAirQualityUV releve =
                mapper.fromOpenMeteo(villeId, response);

        // 3. Enregistrer le releve dans InfluxDB
        repository.save(releve);

        // 4. Retourner le releve
        return releve;
    }
}