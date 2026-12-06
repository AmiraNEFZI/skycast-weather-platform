package com.skycast.favoritespreferences.consumer;

import com.skycast.favoritespreferences.config.RabbitMQConfig;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Service;

@Service
public class FavoriteConsumer {

    @RabbitListener(queues = RabbitMQConfig.FAVORITE_QUEUE)
    public void receiveNotification(String message) {
        System.out.println("===========================");
        System.out.println("    NOUVELLE NOTIFICATION   ");
        System.out.println("===========================");
        System.out.println(message);
        System.out.println("===========================");
    }
}