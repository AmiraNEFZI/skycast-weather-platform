package tn.esprit.notificationalert.Config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.retry.MessageRecoverer;
import org.springframework.amqp.rabbit.retry.RejectAndDontRequeueRecoverer;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class DeadLetterRabbitMQConfig {

    public static final String DEAD_LETTER_EXCHANGE =
            "ms5.dead-letter.exchange";

    public static final String DEAD_LETTER_QUEUE =
            "ms5.dead-letter.queue";

    public static final String DEAD_LETTER_ROUTING_KEY =
            "failed";

    @Bean
    public DirectExchange notificationsDeadLetterExchange() {
        return new DirectExchange(
                DEAD_LETTER_EXCHANGE,
                true,
                false);
    }

    @Bean
    public Queue notificationsDeadLetterQueue() {
        return new Queue(DEAD_LETTER_QUEUE, true);
    }

    @Bean
    public Binding notificationsDeadLetterBinding(
            @Qualifier("notificationsDeadLetterQueue") Queue queue,
            @Qualifier("notificationsDeadLetterExchange")
            DirectExchange exchange) {

        return BindingBuilder
                .bind(queue)
                .to(exchange)
                .with(DEAD_LETTER_ROUTING_KEY);
    }

    @Bean
    public MessageRecoverer notificationsMessageRecoverer() {
        return new RejectAndDontRequeueRecoverer();
    }
}