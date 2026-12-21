package tn.esprit.irrigation.config;

import org.springframework.amqp.core.*;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {
    public static final String EXCHANGE = "skycast.events";
    public static final String TEST_QUEUE = "irrigation.test.queue";
    public static final String LOCATION_DELETED_QUEUE = "irrigation.location.deleted.queue";

    @Bean
    public TopicExchange skycastExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    // File de démonstration : voit tout ce que MS2 publie (irrigation.#). Limitée pour ne pas grossir sans fin.
    @Bean
    public Queue irrigationTestQueue() {
        return QueueBuilder.durable(TEST_QUEUE)
                .withArgument("x-message-ttl", 3_600_000)
                .withArgument("x-max-length", 100)
                .build();
    }

    @Bean
    public Binding irrigationTestBinding(Queue irrigationTestQueue, TopicExchange skycastExchange) {
        return BindingBuilder.bind(irrigationTestQueue).to(skycastExchange).with("irrigation.#");
    }

    // Consumer : MS2 déclare SA queue (comme Candidat dans l'atelier)
    @Bean
    public Queue locationDeletedQueue() {
        return new Queue(LOCATION_DELETED_QUEUE, true);
    }

    @Bean
    public Binding locationDeletedBinding(Queue locationDeletedQueue, TopicExchange skycastExchange) {
        return BindingBuilder.bind(locationDeletedQueue).to(skycastExchange).with("location.deleted");
    }
}
