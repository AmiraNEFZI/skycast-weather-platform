package tn.esprit.notificationalertservice.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    public static final String EXCHANGE = "skycast.exchange";
    public static final String QUEUE = "skycast.air-quality.alerts";
    public static final String ROUTING_KEY = "air-quality.updated";

    @Bean
    public TopicExchange skycastExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    @Bean
    public Queue airQualityAlertsQueue() {
        return new Queue(QUEUE, true);
    }

    @Bean
    public Binding airQualityAlertsBinding(
            Queue airQualityAlertsQueue,
            TopicExchange skycastExchange) {

        return BindingBuilder.bind(airQualityAlertsQueue)
                .to(skycastExchange)
                .with(ROUTING_KEY);
    }
}