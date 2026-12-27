package tn.esprit.notificationalert.Config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AirQualityRabbitMQConfig {

    public static final String ROUTING_KEY =
            "air-quality.updated";

    public static final String QUEUE =
            "ms5.air-quality-updated.queue";

    @Bean
    public Queue airQualityUpdatedQueue() {
        return new Queue(QUEUE, true);
    }

    @Bean
    public Binding airQualityUpdatedBinding(
            @Qualifier("airQualityUpdatedQueue") Queue queue,
            @Qualifier("skycastExchange") TopicExchange exchange) {

        return BindingBuilder
                .bind(queue)
                .to(exchange)
                .with(ROUTING_KEY);
    }
}
