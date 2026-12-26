package com.skycast.forecastservice.service;

import com.skycast.forecastservice.client.MS1LocationClient;
import com.skycast.forecastservice.client.dto.VilleDto;
import com.skycast.forecastservice.document.ConfigurationSynchronisation;
import com.skycast.forecastservice.document.PrevisionHoraire;
import com.skycast.forecastservice.document.PrevisionQuotidienne;
import com.skycast.forecastservice.enums.ConditionMeteo;
import com.skycast.forecastservice.enums.SourcePrevision;
import com.skycast.forecastservice.exception.ResourceNotFoundException;
import com.skycast.forecastservice.exception.ServiceUnavailableException;
import com.skycast.forecastservice.messaging.event.PrevisionsActualiseesEvent;
import com.skycast.forecastservice.repository.ConfigurationSynchronisationRepository;
import feign.FeignException;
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

    private final MS1LocationClient ms1Client;
    private final ConfigurationSynchronisationRepository configRepository;
    private final PrevisionHoraireService previsionHoraireService;
    private final PrevisionQuotidienneService previsionQuotidienneService;
    private final ActivitePlanifieeService activitePlanifieeService;
    private final RabbitTemplate rabbitTemplate;

    @Value("${app.rabbitmq.exchange}")
    private String exchange;

    @Value("${app.rabbitmq.routing-key.previsions-actualisees}")
    private String routingKeyPrevisions;

    private static final String OPEN_METEO_URL =
        "https://api.open-meteo.com/v1/forecast"
        + "?latitude={lat}&longitude={lon}"
        + "&hourly=temperature_2m,precipitation_probability"
        + "&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max"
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
        synchroniser(config);
    }

    /**
     * Synchronise toutes les villes dont la configuration est active
     * et dont la prochaine synchro est due. Appelé par le scheduler.
     */
    public void synchroniserVillesDues() {
        List<ConfigurationSynchronisation> actives = configRepository.findByActiveTrue();
        LocalDateTime now = LocalDateTime.now();

        actives.forEach(config -> {
            if (estDue(config, now)) {
                try {
                    synchroniser(config);
                } catch (Exception e) {
                    log.error("[MS3] Échec de la synchronisation pour villeId={} : {}", config.getVilleId(), e.getMessage());
                    configRepository.save(config); // statut déjà mis à ECHEC dans synchroniser()
                }
            }
        });
    }

    // ── Logique de synchronisation ────────────────────────────────────────────

    @SuppressWarnings("unchecked")
    private void synchroniser(ConfigurationSynchronisation config) {
        String villeId = config.getVilleId();
        log.info("[MS3] Début synchronisation villeId={}", villeId);

        // 1. Récupérer les coordonnées depuis MS1
        VilleDto ville;
        try {
            Long cityId = Long.parseLong(villeId);
            ville = ms1Client.getVilleById(cityId);
        } catch (NumberFormatException e) {
            marquerEchec(config);
            throw new IllegalArgumentException("villeId invalide (doit être numérique): " + villeId);
        } catch (FeignException e) {
            marquerEchec(config);
            throw new ServiceUnavailableException("MS1 indisponible pour villeId=" + villeId);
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
            throw new ServiceUnavailableException("Open-Meteo indisponible pour villeId=" + villeId);
        }

        if (body == null) {
            marquerEchec(config);
            throw new ServiceUnavailableException("Réponse vide d'Open-Meteo pour villeId=" + villeId);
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

        // 7. Publier l'événement PrevisionsActualisees → MS5
        PrevisionsActualiseesEvent event = PrevisionsActualiseesEvent.builder()
                .villeId(villeId)
                .synchroniseLe(LocalDateTime.now())
                .nombrePrevisionsHoraires(nbHoraires)
                .nombrePrevisionsQuotidiennes(nbQuotidiennes)
                .build();
        rabbitTemplate.convertAndSend(exchange, routingKeyPrevisions, event);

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

            if (times == null) return 0;

            List<PrevisionHoraire> previsions = new ArrayList<>();
            for (int i = 0; i < times.size(); i++) {
                LocalDateTime dateHeure = LocalDateTime.parse(times.get(i));
                Double temp = (temperatures != null && i < temperatures.size()) ? temperatures.get(i) : null;
                Integer prob = (precipProbs != null && i < precipProbs.size()) ? precipProbs.get(i) : 0;
                ConditionMeteo condition = (prob != null && prob >= 50) ? ConditionMeteo.PLUIE : ConditionMeteo.ENSOLEILLE;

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

            if (dates == null) return 0;

            List<PrevisionQuotidienne> previsions = new ArrayList<>();
            for (int i = 0; i < dates.size(); i++) {
                LocalDate date = LocalDate.parse(dates.get(i));
                Double max = (tempMax != null && i < tempMax.size()) ? tempMax.get(i) : null;
                Double min = (tempMin != null && i < tempMin.size()) ? tempMin.get(i) : null;
                Integer prob = (precipProbs != null && i < precipProbs.size()) ? precipProbs.get(i) : 0;
                ConditionMeteo condition = (prob != null && prob >= 50) ? ConditionMeteo.PLUIE : ConditionMeteo.ENSOLEILLE;

                previsions.add(PrevisionQuotidienne.builder()
                        .villeId(villeId)
                        .date(date)
                        .temperatureMin(min)
                        .temperatureMax(max)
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
