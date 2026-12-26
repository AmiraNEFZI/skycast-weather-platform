package tn.esprit.weatherhistory.consumer;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.weatherhistory.config.RabbitMQConfig;
import tn.esprit.weatherhistory.repository.ObservationMeteoRepository;

/**
 * Consommateur des événements de MS1 (location-service)
 * - location.deleted : supprimer toutes les observations de la ville
 * 
 * Format JSON attendu (selon RABBITMQ_EVENTS.md de MS1) :
 * {
 *   "cityId": 6,
 *   "villeId": "6",
 *   "cityName": "Sfax",
 *   "occurredAt": "2024-12-25T10:30:00Z"
 * }
 * 
 * Listener idempotent et tolérant aux champs inconnus
 */
@Component
@Profile("!local")
@RequiredArgsConstructor
@Slf4j
public class LocationEventConsumer {

    private final ObservationMeteoRepository observationRepository;
    private final ObjectMapper objectMapper;

    /**
     * Supprimer toutes les observations d'une ville supprimée
     */
    @RabbitListener(queues = RabbitMQConfig.QUEUE_LOCATION_DELETED)
    @Transactional
    public void handleLocationDeleted(String jsonMessage) {
        try {
            JsonNode event = objectMapper.readTree(jsonMessage);
            
            // Extraire villeId (peut être cityId ou villeId selon la version de MS1)
            String villeId = extractVilleId(event);
            if (villeId == null) {
                log.warn("Événement location.deleted sans villeId ni cityId : {}", jsonMessage);
                return;
            }

            String cityName = event.has("cityName") ? event.get("cityName").asText() : "inconnue";
            
            log.info("Réception location.deleted : villeId={}, nom={}", villeId, cityName);
            
            int nbSupprimees = observationRepository.deleteByVilleId(villeId);
            
            if (nbSupprimees > 0) {
                log.info("Suppression de {} observations pour ville '{}' (id={})", 
                         nbSupprimees, cityName, villeId);
            } else {
                log.debug("Aucune observation à supprimer pour ville '{}' (id={})", 
                          cityName, villeId);
            }
            
        } catch (Exception e) {
            log.error("Erreur traitement location.deleted : {}", e.getMessage(), e);
            // Ne pas relancer l'exception : l'événement est consommé (idempotence)
        }
    }

    /**
     * Extraire villeId depuis l'événement (compatibilité cityId/villeId)
     */
    private String extractVilleId(JsonNode event) {
        // Priorité à villeId (texte)
        if (event.has("villeId")) {
            return event.get("villeId").asText();
        }
        
        // Fallback sur cityId (numérique) converti en texte
        if (event.has("cityId")) {
            return String.valueOf(event.get("cityId").asLong());
        }
        
        return null;
    }
}
