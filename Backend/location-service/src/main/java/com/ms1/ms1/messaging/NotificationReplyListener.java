package com.ms1.ms1.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

import static com.ms1.ms1.config.RabbitMQConfig.LOCATION_NOTIFICATIONS_QUEUE;

/** MS1 as consumer: reads replies that MS5 sends after handling a LocationDeleted event. */
@Component
public class NotificationReplyListener {

    private static final Logger log = LoggerFactory.getLogger(NotificationReplyListener.class);

    @RabbitListener(queues = LOCATION_NOTIFICATIONS_QUEUE)
    public void onNotificationProcessed(Message message) {
        log.info("MS5 reply received: {}", new String(message.getBody(), StandardCharsets.UTF_8));
    }
}
