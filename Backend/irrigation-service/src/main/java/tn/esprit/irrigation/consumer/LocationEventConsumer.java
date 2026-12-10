package tn.esprit.irrigation.consumer;

import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Service;
import tn.esprit.irrigation.config.RabbitMQConfig;
import tn.esprit.irrigation.service.ParcelleService;

@Slf4j
@Service
public class LocationEventConsumer {
    private final ParcelleService parcelleService;

    public LocationEventConsumer(ParcelleService parcelleService) {
        this.parcelleService = parcelleService;
    }

    /** Message texte = le villeId de la ville supprimée dans MS1 (ex. "sfax"). */
    @RabbitListener(queues = RabbitMQConfig.LOCATION_DELETED_QUEUE)
    public void villeSupprimee(String villeId) {
        int n = parcelleService.terminerParVille(villeId == null ? "" : villeId.trim());
        log.info("===== Ville supprimée reçue : {} => {} parcelle(s) terminée(s) =====", villeId, n);
    }
}
