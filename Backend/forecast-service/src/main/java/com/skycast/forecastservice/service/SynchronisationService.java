package com.skycast.forecastservice.service;

import com.skycast.forecastservice.client.dto.VilleDto;
import com.skycast.forecastservice.document.ConfigurationSynchronisation;
import com.skycast.forecastservice.document.PrevisionHoraire;
import com.skycast.forecastservice.document.PrevisionQuotidienne;
import com.skycast.forecastservice.enums.ConditionMeteo;
import com.skycast.forecastservice.enums.SourcePrevision;
import com.skycast.forecastservice.exception.ResourceNotFoundException;
import com.skycast.forecastservice.messaging.event.PrevisionsActualiseesEvent;
import com.skycast.forecastservice.repository.ConfigurationSynchronisationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Orchestre la synchronisation des prévisions depuis Open-Meteo.
 * Appelé manuellement par l'admin (POST /api/admin/sync/{villeId})
 * ou automatiquement par le scheduler.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SynchronisationService {

    private final VilleService villeService;
    private final ConfigurationSynchronisationRepository configRepository;
    private final PrevisionHoraireService previsionHoraireService;
    private final PrevisionQuotidienneService previsionQuotidienneService;
    private final ActivitePlanifieeService activitePlanifieeService;
    private final ConcurrentSyncService concurrentSyncService;
    private final RabbitTemplate rabbitTemplate;

    @Value("${app.rabbitmq.exchange}")
    private String exchange;

    @Value("${app.rabbitmq.routing-key.previsions-actualisees}")
    private String routingKeyPrevisions;

    private static final String OPEN_METEO_URL =
        "https://api.open-meteo.com/v1/forecast"
        + "?latitude={lat}&longitude={lon}"
        + "&hourly=temperature_2m,precipitation_probability,weather_code"
        + "&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max,weather_code"
        + "&timezone={tz}&forecast_days={days}";

    // ── Point d'entrée public ─────────────────────────────────────────────────

    /**
     * Force la synchronisation immédiate d'une ville.
     * Lance une exception si la ville ou la configuration est introuvable.
     */
    public void forcerSynchronisation(String villeId) {
        ConfigurationSynchronisation config = configRepository.findByVilleId(villeId)
                .orElseThrow(() -> new ResourceNotFoundException(
                    "Aucune configuration de synchronisation pour la ville : " + villeId));
        executerAvecVerrou(villeId, () -> synchroniser(config));
    }

    /**
     * Synchronise toutes les villes dont la configuration est active
     * et dont la prochaine synchro est due. Appelé par le scheduler.
     * Retente également les configurations avec statut ECHEC.
     */
    public void synchroniserVillesDues() {
        List<ConfigurationSynchronisation> actives = configRepository.findByActiveTrue();

        for (ConfigurationSynchronisation config : actives) {
            String villeId = config.getVilleId();
            try {
                executerAvecVerrou(villeId, () -> {
                    // Relire la configuration sous le verrou : une autre synchro a pu
                    // terminer pendant l'attente (ex. DataInitializer au demarrage).
                    ConfigurationSynchronisation fraiche = configRepository.findByVilleId(villeId).orElse(null);
                    if (fraiche == null || !Boolean.TRUE.equals(fraiche.getActive())) {
                        return;
                    }
                    if (estDue(fraiche, LocalDateTime.now())
                            || "ECHEC".equals(fraiche.getStatutDerniereSynchro())) {
                        synchroniser(fraiche);
                    }
                });
            } catch (Exception e) {
                log.error("[MS3] Échec de la synchronisation pour villeId={} : {}", villeId, e.getMessage());
                // statut déjà mis à ECHEC dans synchroniser()
            }
        }
    }

    private void executerAvecVerrou(String villeId, ConcurrentSyncService.SyncAction action) {
        try {
            concurrentSyncService.executeSyncLocked(villeId, action);
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    // ── Logique de synchronisation ────────────────────────────────────────────

    @SuppressWarnings("unchecked")
    private void synchroniser(ConfigurationSynchronisation config) {
        String villeId = config.getVilleId();
        log.info("[MS3] Début synchronisation villeId={}", villeId);

        // 1. Récupérer les coordonnées depuis MS1
        VilleDto ville;
        try {
            ville = villeService.getVille(villeId);
        } catch (Exception e) {
            marquerEchec(config);
            throw e; // Re-throw to let caller handle
        }

        // 2. Appeler Open-Meteo
        RestTemplate rest = new RestTemplate();
        Map<String, Object> body;
        try {
            body = rest.getForObject(OPEN_METEO_URL, Map.class,
                    ville.getLatitude(), ville.getLongitude(),
                    ville.getTimezone() != null ? ville.getTimezone() : "auto",
                    config.getJoursPrevision());
        } catch (Exception e) {
            marquerEchec(config);
            log.error("[MS3] Échec Open-Meteo pour villeId={}: {}", villeId, e.getMessage());
            throw new RuntimeException("Open-Meteo indisponible pour villeId=" + villeId);
        }

        if (body == null) {
            marquerEchec(config);
            log.error("[MS3] Réponse vide d'Open-Meteo pour villeId={}", villeId);
            throw new RuntimeException("Réponse vide d'Open-Meteo pour villeId=" + villeId);
        }

        // 3. Parser et persister les prévisions horaires
        int nbHoraires = persisterHoraires(villeId, body);

        // 4. Parser et persister les prévisions quotidiennes
        int nbQuotidiennes = persisterQuotidiennes(villeId, body);

        // 5. Marquer la synchro comme réussie
        config.setDerniereSynchro(LocalDateTime.now());
        config.setStatutDerniereSynchro("SUCCES");
        configRepository.save(config);

        // 6. Recalculer les verdicts des activités à venir
        activitePlanifieeService.recalculerVerdictsPourVille(villeId);

        // 7. Publier l'événement PrevisionsActualisees → MS5, MS7
        try {
            PrevisionsActualiseesEvent event = PrevisionsActualiseesEvent.builder()
                    .cityId(ville.getId())
                    .villeId(villeId)
                    .cityName(ville.getName())
                    .synchroniseLe(java.time.Instant.now())
                    .nombrePrevisionsHoraires(nbHoraires)
                    .nombrePrevisionsQuotidiennes(nbQuotidiennes)
                    .occurredAt(java.time.Instant.now())
                    .build();
            rabbitTemplate.convertAndSend(exchange, routingKeyPrevisions, event);
            log.debug("[MS3] Événement PrevisionsActualisees publié pour villeId={}", villeId);
        } catch (Exception e) {
            log.warn("[MS3] Échec publication RabbitMQ pour villeId={}: {}", villeId, e.getMessage());
            // Don't fail the sync request if RabbitMQ is down
        }

        log.info("[MS3] Synchronisation réussie pour villeId={} – {} horaires, {} quotidiennes",
                villeId, nbHoraires, nbQuotidiennes);
    }

    @SuppressWarnings("unchecked")
    private int persisterHoraires(String villeId, Map<String, Object> body) {
        try {
            Map<String, Object> hourly = (Map<String, Object>) body.get("hourly");
            if (hourly == null) return 0;

            List<String> times = (List<String>) hourly.get("time");
            List<Double> temperatures = (List<Double>) hourly.get("temperature_2m");
            List<Integer> precipProbs = (List<Integer>) hourly.get("precipitation_probability");
            List<Integer> weatherCodes = (List<Integer>) hourly.get("weather_code");

            if (times == null) return 0;

            List<PrevisionHoraire> previsions = new ArrayList<>();
            for (int i = 0; i < times.size(); i++) {
                LocalDateTime dateHeure = LocalDateTime.parse(times.get(i));
                Double temp = (temperatures != null && i < temperatures.size()) ? temperatures.get(i) : null;
                Integer prob = (precipProbs != null && i < precipProbs.size()) ? precipProbs.get(i) : 0;
                Integer code = (weatherCodes != null && i < weatherCodes.size()) ? weatherCodes.get(i) : 0;
                
                // Parse Number objects correctly from Open-Meteo (can be Integer or Double)
                if (temp instanceof Number) temp = ((Number) temp).doubleValue();
                if (prob instanceof Number) prob = ((Number) prob).intValue();
                if (code instanceof Number) code = ((Number) code).intValue();
                
                // Map weather code to condition
                ConditionMeteo condition = mapWeatherCodeToCondition(code);

                previsions.add(PrevisionHoraire.builder()
                        .villeId(villeId)
                        .dateHeure(dateHeure)
                        .temperature(temp)
                        .probabilitePluie(prob != null ? prob : 0)
                        .condition(condition)
                        .source(SourcePrevision.OPEN_METEO)
                        .modifieLe(LocalDateTime.now())
                        .build());
            }

            previsions.forEach(previsionHoraireService::upsertOpenMeteo);
            return previsions.size();
        } catch (Exception e) {
            log.warn("[MS3] Erreur parsing prévisions horaires pour villeId={} : {}", villeId, e.getMessage());
            return 0;
        }
    }

    @SuppressWarnings("unchecked")
    private int persisterQuotidiennes(String villeId, Map<String, Object> body) {
        try {
            Map<String, Object> daily = (Map<String, Object>) body.get("daily");
            if (daily == null) return 0;

            List<String> dates = (List<String>) daily.get("time");
            List<Double> tempMax = (List<Double>) daily.get("temperature_2m_max");
            List<Double> tempMin = (List<Double>) daily.get("temperature_2m_min");
            List<Integer> precipProbs = (List<Integer>) daily.get("precipitation_probability_max");
            List<Integer> weatherCodes = (List<Integer>) daily.get("weather_code");

            if (dates == null) return 0;

            List<PrevisionQuotidienne> previsions = new ArrayList<>();
            for (int i = 0; i < dates.size(); i++) {
                LocalDate date = LocalDate.parse(dates.get(i));
                Double max = (tempMax != null && i < tempMax.size()) ? tempMax.get(i) : null;
                Double min = (tempMin != null && i < tempMin.size()) ? tempMin.get(i) : null;
                Integer prob = (precipProbs != null && i < precipProbs.size()) ? precipProbs.get(i) : 0;
                Integer code = (weatherCodes != null && i < weatherCodes.size()) ? weatherCodes.get(i) : 0;
                
                // Parse Number objects correctly from Open-Meteo (can be Integer or Double)
                if (max instanceof Number) max = ((Number) max).doubleValue();
                if (min instanceof Number) min = ((Number) min).doubleValue();
                if (prob instanceof Number) prob = ((Number) prob).intValue();
                if (code instanceof Number) code = ((Number) code).intValue();
                
                // Map weather code to condition
                ConditionMeteo condition = mapWeatherCodeToCondition(code);

                previsions.add(PrevisionQuotidienne.builder()
                        .villeId(villeId)
                        .date(date)
                        .temperatureMin(min)
                        .temperatureMax(max)
                        .probabilitePluie(prob != null ? prob : 0)
                        .condition(condition)
                        .source(SourcePrevision.OPEN_METEO)
                        .modifieLe(LocalDateTime.now())
                        .build());
            }

            previsions.forEach(previsionQuotidienneService::upsertOpenMeteo);
            return previsions.size();
        } catch (Exception e) {
            log.warn("[MS3] Erreur parsing prévisions quotidiennes pour villeId={} : {}", villeId, e.getMessage());
            return 0;
        }
    }

    /**
     * Map Open-Meteo weather code to SkyCast condition.
     * Based on WMO Weather interpretation codes.
     */
    private ConditionMeteo mapWeatherCodeToCondition(Integer code) {
        if (code == null) return ConditionMeteo.ENSOLEILLE;

        return switch (code) {
            case 0 -> ConditionMeteo.ENSOLEILLE;              // Clear sky
            case 1, 2 -> ConditionMeteo.PARTIELLEMENT_NUAGEUX; // Mainly clear, partly cloudy
            case 3 -> ConditionMeteo.NUAGEUX;                 // Overcast
            case 45, 48 -> ConditionMeteo.BROUILLARD;         // Fog
            case 51, 53, 55 -> ConditionMeteo.BRUINE;         // Drizzle
            case 56, 57 -> ConditionMeteo.BRUINE;             // Freezing drizzle
            case 61, 63, 65 -> ConditionMeteo.PLUIE;          // Rain
            case 66, 67 -> ConditionMeteo.PLUIE;              // Freezing rain
            case 71, 73, 75 -> ConditionMeteo.NEIGE;          // Snow fall
            case 77 -> ConditionMeteo.NEIGE;                  // Snow grains
            case 80, 81, 82 -> ConditionMeteo.PLUIE;          // Rain showers
            case 85, 86 -> ConditionMeteo.NEIGE;              // Snow showers
            case 95 -> ConditionMeteo.ORAGE;                  // Thunderstorm
            case 96, 99 -> ConditionMeteo.ORAGE;              // Thunderstorm with hail
            default -> ConditionMeteo.ENSOLEILLE;
        };
    }

    private void marquerEchec(ConfigurationSynchronisation config) {
        config.setDerniereSynchro(LocalDateTime.now());
        config.setStatutDerniereSynchro("ECHEC");
        configRepository.save(config);
    }

    private boolean estDue(ConfigurationSynchronisation config, LocalDateTime now) {
        if (config.getDerniereSynchro() == null) return true;
        LocalDateTime prochaine = config.getDerniereSynchro()
                .plusHours(config.getFrequenceHeures() != null ? config.getFrequenceHeures() : 3);
        return now.isAfter(prochaine) || now.isEqual(prochaine);
    }
}
