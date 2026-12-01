package com.skycast.forecastservice.producer;

import com.skycast.forecastservice.config.RabbitMQConfig;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

@Service
public class ForecastProducer {

    private final RabbitTemplate rabbitTemplate;

    public ForecastProducer(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void envoyerNotification(String message) {
        rabbitTemplate.convertAndSend(RabbitMQConfig.FORECAST_QUEUE, message);
        System.out.println("Notification envoyée à RabbitMQ : " + message);
    }
}
