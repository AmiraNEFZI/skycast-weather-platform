package com.skycast.favoritespreferences.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.JacksonJavaTypeMapper;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Architecture evenementielle SkyCast (RabbitMQ) - cote MS4.
 *
 *  MS4 PRODUCER : publie "favorite.added" sur l'exchange skycast.events
 *  MS4 CONSUMER : ecoute ms4.alert-created.queue (routing key "alert.issued", publie par MS5)
 *  MS4 CONSUMER : ecoute ms4.location-deleted.queue (routing key "location.deleted", publie par MS1)
 *
 * Chaque microservice declare uniquement SA propre queue (celle qu'il consomme).
 * La queue de MS5 est declaree par MS5. Voir RABBITMQ_EVENTS.md.
 */
@Configuration
public class RabbitMQConfig {

    // Exchange commun a tous les microservices SkyCast
    public static final String EXCHANGE = "skycast.events";

    // Evenement publie par MS4 (consomme par MS5)
    public static final String FAVORITE_ADDED_ROUTING_KEY = "favorite.added";

    // Evenement publie par MS5, consomme par MS4
    public static final String ALERT_CREATED_ROUTING_KEY = "alert.issued";
    public static final String ALERT_CREATED_QUEUE = "ms4.alert-created.queue";

    // Evenement publie par MS1, consomme par MS4
    public static final String LOCATION_DELETED_ROUTING_KEY = "location.deleted";
    public static final String LOCATION_DELETED_QUEUE = "ms4.location-deleted.queue";

    @Bean
    public TopicExchange skycastExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    @Bean
    public Queue alertCreatedQueue() {
        return new Queue(ALERT_CREATED_QUEUE, true);
    }

    @Bean
    public Binding alertCreatedBinding(Queue alertCreatedQueue, TopicExchange skycastExchange) {
        return BindingBuilder.bind(alertCreatedQueue).to(skycastExchange).with(ALERT_CREATED_ROUTING_KEY);
    }

    @Bean
    public Queue locationDeletedQueue() {
        return new Queue(LOCATION_DELETED_QUEUE, true);
    }

    @Bean
    public Binding locationDeletedBinding(Queue locationDeletedQueue, TopicExchange skycastExchange) {
        return BindingBuilder.bind(locationDeletedQueue).to(skycastExchange).with(LOCATION_DELETED_ROUTING_KEY);
    }

    /**
     * Les evenements voyagent en JSON. Utilise automatiquement par RabbitTemplate
     * (envoi) et par les @RabbitListener (reception).
     */
    @Bean
    public MessageConverter jsonMessageConverter() {
        // Team contract: always deserialize with MS4's own DTO, never the sender's __TypeId__.
        var converter = new JacksonJsonMessageConverter();
        converter.setTypePrecedence(JacksonJavaTypeMapper.TypePrecedence.INFERRED);
        converter.setAlwaysConvertToInferredType(true);
        return converter;
    }
}
