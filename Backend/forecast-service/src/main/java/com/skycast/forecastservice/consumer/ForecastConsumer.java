package com.skycast.forecastservice.consumer;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/**
 * Consumer pour l'atelier RabbitMQ - communication entre instances MS3
 */
@Service
@ConditionalOnProperty(name = "instance.role", havingValue = "consumer", matchIfMissing = false)
public class ForecastConsumer {

    @RabbitListener(queues = "${app.rabbitmq.queue.atelier-notification}")
    public void recevoirNotification(String message) {
        System.out.println("===========================");
        System.out.println(" NOUVELLE NOTIFICATION MS3 ");
        System.out.println("===========================");
        System.out.println(message);
        System.out.println("===========================");
    }
}
