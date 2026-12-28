package tn.esprit.weatherhistory.consumer;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.weatherhistory.config.RabbitMQConfig;
import tn.esprit.weatherhistory.event.LocationDeletedEvent;
import tn.esprit.weatherhistory.repository.ObservationMeteoRepository;

/**
 * Consommateur des événements de MS1 (location-service)
 * - location.deleted : supprimer toutes les observations de la ville
 *
 * Format JSON attendu (contrat MS1) :
 * {
 *   "cityId": 6,
 *   "villeId": "6",
 *   "cityName": "Sfax",
 *   "occurredAt": "2024-12-25T10:30:00Z"
 * }
 *
 * Listener idempotent et tolérant aux champs inconnus.
 */
@Component
@Profile("!local")
@RequiredArgsConstructor
@Slf4j
public class LocationEventConsumer {

    private final ObservationMeteoRepository observationRepository;

    /**
     * Supprimer toutes les observations d'une ville supprimée.
     */
    @RabbitListener(queues = RabbitMQConfig.QUEUE_LOCATION_DELETED)
    @Transactional
    public void handleLocationDeleted(LocationDeletedEvent event) {
        if (event == null) {
            log.warn("Événement location.deleted nul ignoré");
            return;
        }

        String villeId = extraireVilleId(event);
        if (villeId == null) {
            log.warn("Événement location.deleted sans villeId ni cityId : {}", event);
            return;
        }

        String cityName = event.cityName() != null && !event.cityName().isBlank()
                ? event.cityName()
                : "inconnue";

        log.info("Réception location.deleted : villeId={}, nom={}", villeId, cityName);

        int nbSupprimees = observationRepository.deleteByVilleId(villeId);

        if (nbSupprimees > 0) {
            log.info("Suppression de {} observations pour ville '{}' (id={})",
                    nbSupprimees, cityName, villeId);
        } else {
            log.debug("Aucune observation à supprimer pour ville '{}' (id={})",
                    cityName, villeId);
        }
    }

    /**
     * Extraire villeId depuis l'événement (compatibilité cityId/villeId).
     */
    private String extraireVilleId(LocationDeletedEvent event) {
        if (event.villeId() != null && !event.villeId().isBlank()) {
            return event.villeId().trim();
        }
        if (event.cityId() != null && event.cityId() > 0) {
            return String.valueOf(event.cityId());
        }
        return null;
    }
}
