package tn.esprit.notificationalert.Service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;
import tn.esprit.notificationalert.Config.RabbitMQConfig;
import tn.esprit.notificationalert.event.AlertCancelledEvent;
import tn.esprit.notificationalert.event.AlertIssuedEvent;
import tn.esprit.notificationalert.event.NotificationProcessedEvent;

import java.time.Instant;

@Service
public class AlertEventPublisher {

    public static final String ALERT_ISSUED_KEY = "alert.issued";
    public static final String ALERT_CANCELLED_KEY = "alert.cancelled";
    public static final String NOTIFICATION_PROCESSED_KEY = "notification.processed";

    private static final Logger log =
            LoggerFactory.getLogger(AlertEventPublisher.class);

    private final RabbitTemplate rabbitTemplate;

    public AlertEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public boolean publier(AlertIssuedEvent event) {
        return publier(ALERT_ISSUED_KEY, event);
    }

    public boolean publier(AlertCancelledEvent event) {
        return publier(ALERT_CANCELLED_KEY, event);
    }

    public boolean publierTraitementNotification(
            Long cityId, String villeId, String status) {
        return publier(NOTIFICATION_PROCESSED_KEY,
                new NotificationProcessedEvent(
                        cityId, villeId, status, Instant.now()));
    }

    private boolean publier(String routingKey, Object event) {
        try {
            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.EXCHANGE,
                    routingKey,
                    event);
            log.info("Événement public envoyé à RabbitMQ [{}]", routingKey);
            return true;
        } catch (AmqpException exception) {
            log.warn("RabbitMQ indisponible, événement public non envoyé [{}]: {}",
                    routingKey, exception.getMessage());
            return false;
        }
    }
}
