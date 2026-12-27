package tn.esprit.notificationalert.Consumer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import tn.esprit.notificationalert.Config.RabbitMQConfig;

@Component
public class MeteoConsumer {

    private static final Logger log =
            LoggerFactory.getLogger(MeteoConsumer.class);

    @Value("${server.port}")
    private int port;

    @RabbitListener(queues = RabbitMQConfig.METEO_QUEUE)
    public void recevoir(String message) {
        log.info("Instance {} - Message météo reçu : {}", port, message);
    }
}