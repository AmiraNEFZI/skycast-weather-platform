package com.skycast.forecastservice.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    @Value("${spring.rabbitmq.host}")
    private String host;

    @Value("${spring.rabbitmq.port}")
    private int port;

    @Value("${spring.rabbitmq.username}")
    private String username;

    @Value("${spring.rabbitmq.password}")
    private String password;

    @Value("${app.rabbitmq.exchange}")
    private String exchange;

    @Value("${app.rabbitmq.queue.location-deleted}")
    private String locationDeletedQueue;

    public static final String FORECAST_QUEUE = "forecastQueue";

    // ── Connection factory – lazy connect so app starts without RabbitMQ ──────
    @Bean
    public ConnectionFactory connectionFactory() {
        CachingConnectionFactory factory = new CachingConnectionFactory(host, port);
        factory.setUsername(username);
        factory.setPassword(password);
        // Don't attempt connection at startup – connect on first use
        factory.setConnectionTimeout(3000);
        return factory;
    }

    // ── Exchange ──────────────────────────────────────────────────────────────
    @Bean
    public TopicExchange skyCastExchange() {
        return new TopicExchange(exchange, true, false);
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

    // ── Queue : for Atelier RabbitMQ – communication between instances ────────
    @Bean
    public Queue forecastQueue() {
        return new Queue(FORECAST_QUEUE, true);
    }

    // ── JSON serializer ───────────────────────────────────────────────────────
    @Bean
    public MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(jsonMessageConverter());
        return template;
    }
}
