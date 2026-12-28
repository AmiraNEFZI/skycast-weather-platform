package tn.esprit.weatherhistory.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.JacksonJavaTypeMapper;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * Configuration RabbitMQ pour MS7
 * - Exchange : skycast.events (topic, durable)
 * - Queue : history.location.deleted.queue -> location.deleted (suppression observations)
 */
@Configuration
@Profile("!local")
public class RabbitMQConfig {

    public static final String EXCHANGE_NAME = "skycast.events";
    public static final String QUEUE_LOCATION_DELETED = "history.location.deleted.queue";
    public static final String ROUTING_KEY_LOCATION_DELETED = "location.deleted";

    @Bean
    public TopicExchange topicExchange() {
        return new TopicExchange(EXCHANGE_NAME, true, false);
    }

    @Bean
    public Queue queueLocationDeleted() {
        return new Queue(QUEUE_LOCATION_DELETED, true);
    }

    @Bean
    public Binding bindingLocationDeleted(Queue queueLocationDeleted, TopicExchange topicExchange) {
        return BindingBuilder.bind(queueLocationDeleted)
                .to(topicExchange)
                .with(ROUTING_KEY_LOCATION_DELETED);
    }

    @Bean
    public JacksonJsonMessageConverter messageConverter() {
        var converter = new JacksonJsonMessageConverter();
        // Contrat equipe : deserialiser avec le DTO du service, pas le nom de classe de l'emetteur.
        converter.setTypePrecedence(JacksonJavaTypeMapper.TypePrecedence.INFERRED);
        converter.setAlwaysConvertToInferredType(true);
        return converter;
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory,
                                         JacksonJsonMessageConverter messageConverter) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(messageConverter);
        return template;
    }
}
