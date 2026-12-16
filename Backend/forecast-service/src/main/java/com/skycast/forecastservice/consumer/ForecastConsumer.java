package com.skycast.forecastservice.consumer;

import com.skycast.forecastservice.config.RabbitMQConfig;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

@Service
@ConditionalOnProperty(name = "instance.role", havingValue = "consumer", matchIfMissing = false)
public class ForecastConsumer {

    @RabbitListener(queues = RabbitMQConfig.FORECAST_QUEUE)
    public void recevoirNotification(String message) {
        System.out.println("===========================");
        System.out.println(" NOUVELLE NOTIFICATION MS3 ");
        System.out.println("===========================");
        System.out.println(message);
        System.out.println("===========================");
    }
}
