package com.skycast.forecastservice.messaging;

import com.skycast.forecastservice.messaging.event.LocationDeletedEvent;
import com.skycast.forecastservice.repository.ActivitePlanifieeRepository;
import com.skycast.forecastservice.repository.ConfigurationSynchronisationRepository;
import com.skycast.forecastservice.repository.PrevisionHoraireRepository;
import com.skycast.forecastservice.repository.PrevisionQuotidienneRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * Consomme l'événement LocationDeleted envoyé par MS1.
 * Supprime toutes les données MS3 liées à la ville supprimée.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LocationDeletedListener {

    private final PrevisionHoraireRepository previsionHoraireRepository;
    private final PrevisionQuotidienneRepository previsionQuotidienneRepository;
    private final ActivitePlanifieeRepository activitePlanifieeRepository;
    private final ConfigurationSynchronisationRepository configurationRepository;

    @RabbitListener(queues = "${app.rabbitmq.queue.location-deleted}")
    public void handleLocationDeleted(LocationDeletedEvent event) {
        // Idempotent: Ignore event if no ID provided
        if (event.getCityId() == null && event.getVilleId() == null) {
            log.warn("[MS3] LocationDeleted reçu sans cityId ni villeId – ignoré");
            return;
        }

        String villeId = event.getVilleId() != null ? event.getVilleId() : String.valueOf(event.getCityId());
        log.info("[MS3] LocationDeleted reçu pour villeId={} cityName={}", villeId, event.getCityName());

        // Idempotent deletion: MongoDB deleteBy* methods are idempotent (succeed even if 0 docs found)
        previsionHoraireRepository.deleteByVilleId(villeId);
        previsionQuotidienneRepository.deleteByVilleId(villeId);
        activitePlanifieeRepository.deleteByVilleId(villeId);
        configurationRepository.deleteByVilleId(villeId);

        log.info("[MS3] Données supprimées pour villeId={}", villeId);
    }
}
