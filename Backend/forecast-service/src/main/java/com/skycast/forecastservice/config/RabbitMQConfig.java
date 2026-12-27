package com.skycast.forecastservice.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.*;
import org.springframework.amqp.support.converter.Jackson2JavaTypeMapper;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configuration RabbitMQ pour MS3.
 * Utilise Spring Boot's auto-configured ConnectionFactory et RabbitTemplate.
 * Déclare seulement les queues propres à MS3.
 */
@Configuration
public class RabbitMQConfig {

    @Value("${app.rabbitmq.exchange}")
    private String exchange;

    @Value("${app.rabbitmq.queue.location-deleted}")
    private String locationDeletedQueue;

    @Value("${app.rabbitmq.queue.location-city-stored}")
    private String locationCityStoredQueue;

    @Value("${app.rabbitmq.queue.atelier-notification}")
    private String atelierNotificationQueue;

    // ── Exchange ──────────────────────────────────────────────────────────────
    @Bean
    public TopicExchange skyCastExchange() {
        return new TopicExchange(exchange, true, false);  // durable=true, autoDelete=false
    }

    // ── Queue : receive LocationDeleted from MS1 ──────────────────────────────
    @Bean
    public Queue locationDeletedQueue() {
        return QueueBuilder.durable(locationDeletedQueue).build();
    }

    @Bean
    public Binding locationDeletedBinding(Queue locationDeletedQueue, TopicExchange skyCastExchange) {
        return BindingBuilder.bind(locationDeletedQueue)
                .to(skyCastExchange)
                .with("location.deleted");
    }

    // ── Queue : receive LocationCityStored from MS1 ───────────────────────────
    @Bean
    public Queue locationCityStoredQueue() {
        return QueueBuilder.durable(locationCityStoredQueue).build();
    }

    @Bean
    public Binding locationCityStoredBinding(Queue locationCityStoredQueue, TopicExchange skyCastExchange) {
        return BindingBuilder.bind(locationCityStoredQueue)
                .to(skyCastExchange)
                .with("location.city.stored");
    }

    // ── Queue : for Atelier RabbitMQ – communication between instances ────────
    @Bean
    public Queue atelierNotificationQueue() {
        return QueueBuilder.durable(atelierNotificationQueue).build();
    }

    // ── JSON serializer avec INFERRED type precedence ─────────────────────────
    @Bean
    public MessageConverter jsonMessageConverter(ObjectMapper objectMapper) {
        var converter = new Jackson2JsonMessageConverter(objectMapper);
        // Team contract: always deserialize with this service's own DTO, never the sender's class name.
        converter.setTypePrecedence(Jackson2JavaTypeMapper.TypePrecedence.INFERRED);
        converter.setAlwaysConvertToInferredType(true);
        return converter;
    }
}
