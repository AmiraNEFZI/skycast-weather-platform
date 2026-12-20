package com.ms1.ms1.messaging;

import com.ms1.ms1.event.NotificationProcessedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import static com.ms1.ms1.config.RabbitMQConfig.LOCATION_NOTIFICATIONS_QUEUE;

/**
 * MS1 as consumer: reads replies that MS5 sends after handling a {@code location.deleted} event.
 *
 * <p>Invalid JSON is rejected without being requeued ({@code default-requeue-rejected=false}).
 * Handling is log-only and therefore idempotent if RabbitMQ delivers the same reply twice.</p>
 */
@Component
public class NotificationReplyListener {

    private static final Logger log = LoggerFactory.getLogger(NotificationReplyListener.class);

    @RabbitListener(queues = LOCATION_NOTIFICATIONS_QUEUE)
    public void onNotificationProcessed(NotificationProcessedEvent event) {
        log.info("MS5 reply received: cityId={}, villeId={}, status={}, occurredAt={}",
                event.cityId(), event.villeId(), event.status(), event.occurredAt());
    }
}
