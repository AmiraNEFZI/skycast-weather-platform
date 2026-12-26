package tn.esprit.notificationalert.Consumer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tn.esprit.notificationalert.Config.RabbitMQConfig;
import tn.esprit.notificationalert.Entity.Notification;
import tn.esprit.notificationalert.Service.NotificationService;
import tn.esprit.notificationalert.event.ReserveLowEvent;

@Component
public class ReserveLowConsumer {

    private static final Logger log =
            LoggerFactory.getLogger(ReserveLowConsumer.class);

    private final NotificationService notificationService;

    public ReserveLowConsumer(
            NotificationService notificationService) {

        this.notificationService = notificationService;
    }

    @RabbitListener(queues = RabbitMQConfig.RESERVE_LOW_QUEUE)
    public void recevoir(ReserveLowEvent event) {

        try {
            Notification notification =
                    notificationService.creerPourReserveBasse(event);

            log.info(
                    "irrigation.reserve.low traité : "
                            + "parcelleId={}, notificationId={}",
                    event.parcelleId(),
                    notification.getId());

        } catch (IllegalArgumentException exception) {

            log.warn(
                    "Événement irrigation.reserve.low invalide : {}",
                    exception.getMessage());

            throw new AmqpRejectAndDontRequeueException(
                    "Événement réserve basse invalide.",
                    exception);
        }
    }
}