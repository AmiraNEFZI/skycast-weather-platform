package com.skycast.forecastservice.producer;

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

    private final RabbitTemplate rabbitTemplate;

    @Value("${app.rabbitmq.queue.atelier-notification}")
    private String atelierNotificationQueue;

    public ForecastProducer(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void envoyerNotification(String message) {
        rabbitTemplate.convertAndSend(atelierNotificationQueue, message);
        System.out.println("Notification envoyée à RabbitMQ : " + message);
    }
}
