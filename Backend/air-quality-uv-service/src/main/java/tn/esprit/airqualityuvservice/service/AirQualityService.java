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
import tn.esprit.airqualityuvservice.client.LocationClient;
import tn.esprit.airqualityuvservice.client.dto.VilleDto;
import feign.FeignException;
import feign.RetryableException;
import feign.codec.DecodeException;
import tn.esprit.airqualityuvservice.messaging.AirQualityEvent;
import tn.esprit.airqualityuvservice.messaging.AirQualityPublisher;
import java.util.UUID;
import org.springframework.amqp.AmqpException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.nio.charset.StandardCharsets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
@Service
public class AirQualityService {

    private final AirQualityRepository repository;
    private final OpenMeteoClient openMeteoClient;
    private final AirQualityMapper mapper;
    private final LocationClient locationClient;
    private final AirQualityPublisher publisher;

    private static final Logger log =
            LoggerFactory.getLogger(AirQualityService.class);
    @Value("${air-quality.cache.ttl-minutes}")
    private long cacheTtlMinutes;

    public AirQualityService(
            AirQualityRepository repository,
            OpenMeteoClient openMeteoClient,
            AirQualityMapper mapper,
            LocationClient locationClient,
            AirQualityPublisher publisher) {

        this.repository = repository;
        this.openMeteoClient = openMeteoClient;
        this.mapper = mapper;
        this.locationClient = locationClient;
        this.publisher = publisher;
    }

    public Optional<ReleveAirQualityUV> getCurrent(Long villeId) {

        validateVilleId(villeId);

        return repository.findLatestByVilleId(villeId);
    }

    public List<ReleveAirQualityUV> getHistory(
            Long villeId, int hours) {

        validateVilleId(villeId);

        if (hours <= 0 || hours > 720) {
            throw new IllegalArgumentException(
                    "La periode doit etre comprise entre 1 et 720 heures."
            );
        }

        return repository.findHistoryByVilleId(villeId, hours);
    }

    public Optional<Double> getAverageAqi(Long villeId) {

        validateVilleId(villeId);

        return repository.calculateAverageAqi(villeId);
    }

    private void validateVilleId(Long villeId) {

        if (villeId == null || villeId <= 0) {
            throw new IllegalArgumentException(
                    "L'identifiant de la ville doit etre positif."
            );
        }
    }


    private String generateEventId(ReleveAirQualityUV releve) {

        String eventKey = releve.getVilleId()
                + "|" + releve.getTimestamp()
                + "|" + releve.getUsAqi()
                + "|" + releve.getPm25()
                + "|" + releve.getPm10()
                + "|" + releve.getUvIndex();

        return UUID.nameUUIDFromBytes(
                eventKey.getBytes(StandardCharsets.UTF_8)
        ).toString();
    }

    private void publishAirQualityEvent(ReleveAirQualityUV releve) {

        AirQualityEvent evenement = new AirQualityEvent(
                generateEventId(releve),
                releve.getVilleId(),
                releve.getTimestamp().toString(),
                releve.getUsAqi(),
                releve.getPm25(),
                releve.getPm10(),
                releve.getUvIndex()
        );

        try {

            publisher.envoyerMesures(evenement);

        } catch (AmqpException | IllegalArgumentException e) {

            log.error(
                    "Echec de publication RabbitMQ pour la ville {}",
                    releve.getVilleId(),
                    e
            );
        }
    }

    private VilleDto getVille(Long villeId) {

        validateVilleId(villeId);

        VilleDto ville;

        try {
            ville = locationClient.findById(villeId);
        } catch (FeignException.NotFound e) {

            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Ville introuvable dans MS1",
                    e
            );

        } catch (DecodeException e) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Reponse invalide du service de localisation",
                    e
            );

        } catch (RetryableException e) {

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Service de localisation indisponible",
                    e
            );

        } catch (FeignException e) {

            if (e.status() == 503) {
                throw new ResponseStatusException(
                        HttpStatus.SERVICE_UNAVAILABLE,
                        "Service de localisation indisponible",
                        e
                );
            }

            if (e.status() == 409) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Conflit retourne par le service de localisation",
                        e
                );
            }

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Erreur de communication avec MS1",
                    e
            );
        }

        if (ville == null
                || ville.latitude() == null
                || ville.longitude() == null
                || !Double.isFinite(ville.latitude())
                || !Double.isFinite(ville.longitude())
                || ville.latitude() < -90
                || ville.latitude() > 90
                || ville.longitude() < -180
                || ville.longitude() > 180) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Coordonnees geographiques invalides dans MS1"
            );
        }

        return ville;
    }
    public ReleveAirQualityUV sync(Long villeId) {

        VilleDto ville = getVille(villeId);

        return sync(
                villeId,
                ville.latitude(),
                ville.longitude()
        );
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
            Long villeId) {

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

            return sync(villeId);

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
            Long villeId,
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

    public void deleteReleve(Long villeId, Instant timestamp) {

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
            Long villeId,
            double latitude,
            double longitude) {

        validateVilleId(villeId);

        if (!Double.isFinite(latitude)
                || latitude < -90 || latitude > 90) {

            throw new IllegalArgumentException("Latitude invalide");
        }

        if (!Double.isFinite(longitude)
                || longitude < -180 || longitude > 180) {

            throw new IllegalArgumentException("Longitude invalide");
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

        // 3. Enregistrer dans InfluxDB
        repository.save(releve);

        // 4. Publier un evenement RabbitMQ
        publishAirQualityEvent(releve);

        // 5. Retourner le releve
        return releve;
    }
}