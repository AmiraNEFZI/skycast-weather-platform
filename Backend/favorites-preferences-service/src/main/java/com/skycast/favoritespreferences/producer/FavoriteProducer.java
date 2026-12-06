package com.skycast.favoritespreferences.producer;

import com.skycast.favoritespreferences.config.RabbitMQConfig;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

@Service
public class FavoriteProducer {

    private final RabbitTemplate rabbitTemplate;

    public FavoriteProducer(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void sendNotification(String message) {
        rabbitTemplate.convertAndSend(RabbitMQConfig.FAVORITE_QUEUE, message);
        System.out.println("Notification envoyée à RabbitMQ : " + message);
    }
}