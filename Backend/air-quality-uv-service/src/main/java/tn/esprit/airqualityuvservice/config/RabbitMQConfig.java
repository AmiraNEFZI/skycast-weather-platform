package tn.esprit.airqualityuvservice.config;

import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Declares the shared SkyCast exchange so MS6 can publish even before MS5
 * has created its queue and binding. Properties match MS3/MS5 conventions:
 * durable topic exchange named skycast.events.
 */
@Configuration
public class RabbitMQConfig {

    public static final String EXCHANGE = "skycast.events";
    public static final String AIR_QUALITY_UPDATED_KEY = "air-quality.updated";

    @Bean
    public TopicExchange skycastEventsExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }
}
