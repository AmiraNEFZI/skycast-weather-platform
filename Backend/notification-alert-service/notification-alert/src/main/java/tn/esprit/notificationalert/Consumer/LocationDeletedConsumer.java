package tn.esprit.notificationalert.Consumer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tn.esprit.notificationalert.Config.RabbitMQConfig;
import tn.esprit.notificationalert.Service.AlertEventPublisher;
import tn.esprit.notificationalert.Service.LocationDeletedService;
import tn.esprit.notificationalert.event.LocationDeletedEvent;

@Component
public class LocationDeletedConsumer {

    private static final Logger log =
            LoggerFactory.getLogger(LocationDeletedConsumer.class);

    private final LocationDeletedService service;
    private final AlertEventPublisher publisher;

    public LocationDeletedConsumer(
            LocationDeletedService service,
            AlertEventPublisher publisher) {
        this.service = service;
        this.publisher = publisher;
    }

    @RabbitListener(queues = RabbitMQConfig.LOCATION_DELETED_QUEUE)
    public void recevoir(LocationDeletedEvent event) {
        Long cityId = resoudreCityId(event);

        if (cityId == null) {
            log.warn(
                    "location.deleted invalide : cityId/villeId absent pour {}",
                    event);
            throw new AmqpRejectAndDontRequeueException(
                    "Evenement location.deleted sans identifiant de ville.");
        }

        LocationDeletedService.ResultatSuppressionVille resultat =
                service.supprimerPourVille(cityId);

        log.info(
                "location.deleted traite : cityId={}, ville={}, regles supprimees={}, alertes publiques supprimees={}",
                cityId,
                event.cityName(),
                resultat.reglesSupprimees(),
                resultat.alertesPubliquesSupprimees());

        // Réponse à MS1 sur la channel location.notifications (idempotente côté MS1).
        publisher.publierTraitementNotification(
                cityId, event.villeId(), "PROCESSED");
    }

    private Long resoudreCityId(LocationDeletedEvent event) {
        if (event == null) {
            return null;
        }

        if (event.cityId() != null && event.cityId() > 0) {
            return event.cityId();
        }

        if (event.villeId() != null && event.villeId().trim().matches("[1-9][0-9]*")) {
            try {
                return Long.parseLong(event.villeId().trim());
            } catch (NumberFormatException exception) {
                return null;
            }
        }

        return null;
    }
}
