package tn.esprit.irrigation.consumer;

import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Service;
import tn.esprit.irrigation.config.RabbitMQConfig;
import tn.esprit.irrigation.event.LocationDeletedEvent;
import tn.esprit.irrigation.service.ParcelleService;

@Slf4j
@Service
public class LocationEventConsumer {
    private final ParcelleService parcelleService;

    public LocationEventConsumer(ParcelleService parcelleService) {
        this.parcelleService = parcelleService;
    }

    /**
     * MS1 publie un evenement JSON sur "location.deleted".
     * On utilise le villeId numerique du contrat (ex. "6"), avec fallback sur cityId.
     * Traitement idempotent : seules les parcelles encore ACTIVE sont terminees.
     */
    @RabbitListener(queues = RabbitMQConfig.LOCATION_DELETED_QUEUE)
    public void onLocationDeleted(LocationDeletedEvent event) {
        if (event == null) {
            log.warn("[RabbitMQ -> MS2] location.deleted vide, evenement ignore");
            return;
        }
        String villeId = resolveVilleId(event);
        if (villeId.isEmpty()) {
            log.warn("[RabbitMQ -> MS2] location.deleted sans villeId/cityId, evenement ignore : {}", event);
            return;
        }
        int n = parcelleService.terminerParVille(villeId);
        log.info("[RabbitMQ -> MS2] ville supprimee {} (cityId={}) => {} parcelle(s) terminee(s)",
                villeId, event.cityId(), n);
    }

    private static String resolveVilleId(LocationDeletedEvent event) {
        if (event.villeId() != null && !event.villeId().isBlank()) {
            return event.villeId().trim();
        }
        return event.cityId() == null ? "" : String.valueOf(event.cityId());
    }
}
