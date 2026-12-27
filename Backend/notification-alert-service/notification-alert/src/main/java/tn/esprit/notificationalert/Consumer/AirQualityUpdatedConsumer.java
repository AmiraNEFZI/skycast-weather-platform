package tn.esprit.notificationalert.Consumer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tn.esprit.notificationalert.Config.AirQualityRabbitMQConfig;
import tn.esprit.notificationalert.Service.AirQualityAlertService;
import tn.esprit.notificationalert.event.AirQualityUpdatedEvent;

@Component
public class AirQualityUpdatedConsumer {

    private static final Logger log =
            LoggerFactory.getLogger(AirQualityUpdatedConsumer.class);

    private final AirQualityAlertService service;

    public AirQualityUpdatedConsumer(AirQualityAlertService service) {
        this.service = service;
    }

    @RabbitListener(queues = AirQualityRabbitMQConfig.QUEUE)
    public void recevoir(AirQualityUpdatedEvent event) {
        try {
            int notificationsCreees = service.traiter(event);

            log.info(
                    "air-quality.updated traité : "
                            + "eventId={}, ville={}, notifications créées={}",
                    event.eventId(),
                    event.localisationId(),
                    notificationsCreees);

        } catch (IllegalArgumentException exception) {
            log.warn(
                    "Événement air-quality.updated invalide : {}",
                    exception.getMessage());

            throw new AmqpRejectAndDontRequeueException(
                    "Événement qualité de l'air invalide.",
                    exception);
        }
    }
}