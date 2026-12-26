package tn.esprit.notificationalert.Consumer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tn.esprit.notificationalert.Config.RabbitMQConfig;
import tn.esprit.notificationalert.Service.NotificationService;
import tn.esprit.notificationalert.event.RestrictionPublishedEvent;

@Component
public class RestrictionPublishedConsumer {
    private static final Logger log =
            LoggerFactory.getLogger(RestrictionPublishedConsumer.class);

    private final NotificationService notificationService;

    public RestrictionPublishedConsumer(
            NotificationService notificationService) {

        this.notificationService = notificationService;
    }

    @RabbitListener(queues = RabbitMQConfig.RESTRICTION_QUEUE)
    public void recevoir(RestrictionPublishedEvent event) {

        try {
            int destinatairesTraites =
                    notificationService.creerPourRestriction(event);

            log.info(
                    "irrigation.restriction.published traité : "
                            + "restrictionId={}, destinatairesTraites={}",
                    event.restrictionId(),
                    destinatairesTraites);

        } catch (IllegalArgumentException exception) {
            log.warn(
                    "Événement restriction invalide : {}",
                    exception.getMessage());

            throw new AmqpRejectAndDontRequeueException(
                    "Événement restriction invalide.",
                    exception);
        }
    }
}