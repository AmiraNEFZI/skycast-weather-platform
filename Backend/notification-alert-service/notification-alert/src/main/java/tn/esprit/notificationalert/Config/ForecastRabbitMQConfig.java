package tn.esprit.notificationalert.Config;

import org.springframework.amqp.core.*;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

@Configuration
@Profile({"forecast-fixtures", "forecast-rest"})
public class ForecastRabbitMQConfig {

    public static final String ROUTING_KEY =
            "previsions.actualisees";

    public static final String QUEUE =
            "ms5.previsions-actualisees.queue";

    @Bean
    public Queue previsionsActualiseesQueue() {
        return QueueBuilder.durable(QUEUE)
                .deadLetterExchange(
                        DeadLetterRabbitMQConfig.DEAD_LETTER_EXCHANGE)
                .deadLetterRoutingKey(
                        DeadLetterRabbitMQConfig.DEAD_LETTER_ROUTING_KEY)
                .build();
    }

    @Bean
    public Binding previsionsActualiseesBinding(
            @Qualifier("previsionsActualiseesQueue") Queue queue,
            @Qualifier("skycastExchange") TopicExchange exchange) {

        return BindingBuilder.bind(queue)
                .to(exchange)
                .with(ROUTING_KEY);
    }
}