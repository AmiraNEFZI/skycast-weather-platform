package com.skycast.forecastservice.producer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/**
 * Producer pour l'atelier RabbitMQ - communication entre instances MS3
 */
@Service
@ConditionalOnProperty(name = "rabbitmq.enabled", havingValue = "true", matchIfMissing = true)
public class ForecastProducer {

    private static final Logger log = LoggerFactory.getLogger(ForecastProducer.class);

    private final RabbitTemplate rabbitTemplate;

    @Value("${app.rabbitmq.queue.atelier-notification}")
    private String atelierNotificationQueue;

    public ForecastProducer(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void envoyerNotification(String message) {
        try {
            rabbitTemplate.convertAndSend(atelierNotificationQueue, message);
            log.info("Notification envoyée à RabbitMQ : {}", message);
        } catch (AmqpException exception) {
            // Team contract: a broker outage must never fail the caller.
            log.warn("RabbitMQ indisponible, notification atelier non envoyée : {}",
                    exception.getMessage());
        }
    }
}
