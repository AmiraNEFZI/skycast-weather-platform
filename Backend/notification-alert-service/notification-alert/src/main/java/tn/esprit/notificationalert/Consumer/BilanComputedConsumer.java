package tn.esprit.notificationalert.Consumer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tn.esprit.notificationalert.Config.BilanRabbitMQConfig;
import tn.esprit.notificationalert.Entity.Notification;
import tn.esprit.notificationalert.Service.BilanNotificationService;
import tn.esprit.notificationalert.event.BilanComputedEvent;

@Component
public class BilanComputedConsumer {

    private static final Logger log =
            LoggerFactory.getLogger(BilanComputedConsumer.class);

    private final BilanNotificationService service;

    public BilanComputedConsumer(BilanNotificationService service) {
        this.service = service;
    }

    @RabbitListener(queues = BilanRabbitMQConfig.BILAN_QUEUE)
    public void recevoir(BilanComputedEvent event) {

        try {
            Notification notification = service.creerPourBilan(event);

            log.info(
                    "irrigation.bilan.computed traité : "
                            + "parcelleId={}, notificationId={}",
                    event.parcelleId(),
                    notification.getId());

        } catch (IllegalArgumentException exception) {
            log.warn(
                    "Événement bilan invalide : {}",
                    exception.getMessage());

            throw new AmqpRejectAndDontRequeueException(
                    "Événement bilan invalide.",
                    exception);
        }
    }
}