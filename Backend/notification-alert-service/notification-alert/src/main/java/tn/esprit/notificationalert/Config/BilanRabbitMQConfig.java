package tn.esprit.notificationalert.Config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class BilanRabbitMQConfig {

    public static final String BILAN_KEY =
            "irrigation.bilan.computed";

    public static final String BILAN_QUEUE =
            "ms5.irrigation.bilan.queue";

    @Bean
    public Queue bilanQueue() {
        return new Queue(BILAN_QUEUE, true);
    }

    @Bean
    public Binding bilanBinding(
            @Qualifier("bilanQueue") Queue queue,
            @Qualifier("skycastExchange") TopicExchange exchange) {

        return BindingBuilder
                .bind(queue)
                .to(exchange)
                .with(BILAN_KEY);
    }
}