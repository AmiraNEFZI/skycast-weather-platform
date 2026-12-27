package com.ms1.ms1.messaging;

import com.ms1.ms1.event.AlertCancelledEvent;
import com.ms1.ms1.event.AlertIssuedEvent;
import com.ms1.ms1.service.CityAlertService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import static com.ms1.ms1.config.RabbitMQConfig.LOCATION_ALERT_CANCELLED_QUEUE;
import static com.ms1.ms1.config.RabbitMQConfig.LOCATION_ALERT_ISSUED_QUEUE;

/**
 * MS1 as consumer of MS5's alert lifecycle events.
 *
 * <p>Each event type has its own durable MS1 queue bound to {@code skycast.events}
 * (following the same one-queue-per-event-type pattern as the other SkyCast consumers).
 * The JSON converter deserializes with MS1's record type, ignoring foreign type headers and
 * unknown fields. Validation/business errors propagate, so the container rejects the message
 * without requeueing ({@code default-requeue-rejected=false}); valid redeliveries are
 * idempotent in {@link CityAlertService}.</p>
 */
@Component
public class CityAlertListener {

    private static final Logger log = LoggerFactory.getLogger(CityAlertListener.class);

    private final CityAlertService cityAlertService;

    public CityAlertListener(CityAlertService cityAlertService) {
        this.cityAlertService = cityAlertService;
    }

    @RabbitListener(queues = LOCATION_ALERT_ISSUED_QUEUE)
    public void onAlertIssued(AlertIssuedEvent event) {
        log.debug("MS5 alert.issued received: {}", event);
        cityAlertService.onAlertIssued(event);
    }

    @RabbitListener(queues = LOCATION_ALERT_CANCELLED_QUEUE)
    public void onAlertCancelled(AlertCancelledEvent event) {
        log.debug("MS5 alert.cancelled received: {}", event);
        cityAlertService.onAlertCancelled(event);
    }
}
