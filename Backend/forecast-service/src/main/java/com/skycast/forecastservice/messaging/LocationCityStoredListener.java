package com.skycast.forecastservice.messaging;

import com.skycast.forecastservice.document.ConfigurationSynchronisation;
import com.skycast.forecastservice.messaging.event.LocationCityStoredEvent;
import com.skycast.forecastservice.repository.ConfigurationSynchronisationRepository;
import com.skycast.forecastservice.service.SynchronisationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * Listener for location.city.stored events from MS1.
 * When a new city is added to MS1, MS3 automatically creates a sync config and starts syncing.
 * 
 * Idempotent: Safe to receive the same event multiple times (checks if config exists).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LocationCityStoredListener {

    private final ConfigurationSynchronisationRepository configRepository;
    private final SynchronisationService synchronisationService;

    @RabbitListener(queues = "${app.rabbitmq.queue.location-city-stored}")
    public void handleLocationCityStored(LocationCityStoredEvent event) {
        // Idempotent: Ignore event if no ID provided
        if (event.getCityId() == null && event.getVilleId() == null) {
            log.warn("[MS3] LocationCityStored reçu sans cityId ni villeId – ignoré");
            return;
        }

        String villeId = event.getVilleId() != null ? event.getVilleId() : String.valueOf(event.getCityId());
        log.info("[MS3] LocationCityStored reçu pour villeId={} cityName={} country={}", 
            villeId, event.getCityName(), event.getCountry());

        // Idempotent: Check if config already exists
        if (configRepository.existsByVilleId(villeId)) {
            log.debug("[MS3] Config déjà existe pour villeId={} – ignoré", villeId);
            return;
        }

        try {
            // Create default config
            ConfigurationSynchronisation config = ConfigurationSynchronisation.builder()
                    .villeId(villeId)
                    .active(true)
                    .frequenceHeures(3) // 3-hour refresh interval
                    .joursPrevision(7)  // 7-day forecast
                    .derniereSynchro(null)
                    .statutDerniereSynchro(null)
                    .modifiePar("system-auto")
                    .build();

            ConfigurationSynchronisation saved = configRepository.save(config);
            log.info("[MS3] Config de synchronisation créée pour villeId={}: id={}", villeId, saved.getId());

            // Trigger immediate synchronization (non-blocking)
            try {
                synchronisationService.forcerSynchronisation(villeId);
                log.info("[MS3] Synchronisation lancée pour la nouvelle ville villeId={}", villeId);
            } catch (Exception syncError) {
                log.warn("[MS3] Erreur lors de la synchro initiale pour villeId={}: {}", 
                    villeId, syncError.getMessage());
                // Don't fail - config was created, sync can retry later via scheduler
            }
        } catch (Exception e) {
            log.error("[MS3] Erreur lors du traitement LocationCityStored pour villeId={}: {}", 
                villeId, e.getMessage(), e);
            // Don't rethrow - let RabbitMQ handle retries if needed
        }
    }
}
