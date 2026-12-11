package com.ms1.ms1.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.annotation.EnableRabbit;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * MS1 publishes city events and also consumes replies from the notification service (MS5).
 * Boot 4 does not auto-configure RabbitMQ here, so every piece is declared explicitly.
 */
@Configuration
@EnableRabbit
public class RabbitMQConfig {

    // MS1 -> MS5
    public static final String LOCATION_EXCHANGE = "location.events";
    public static final String CITY_STORED_ROUTING_KEY = "location.city.stored";
    public static final String LOCATION_DELETED_ROUTING_KEY = "location.deleted";

    // MS5 -> MS1
    public static final String NOTIFICATION_EXCHANGE = "notification.events";
    public static final String NOTIFICATION_PROCESSED_ROUTING_KEY = "notification.processed";
    public static final String LOCATION_NOTIFICATIONS_QUEUE = "location.notifications";

    @Bean
    public TopicExchange locationExchange() {
        return new TopicExchange(LOCATION_EXCHANGE, true, false);
    }

    @Bean
    public TopicExchange notificationExchange() {
        return new TopicExchange(NOTIFICATION_EXCHANGE, true, false);
    }

    /** Queue MS1 reads MS5's replies from. */
    @Bean
    public Queue locationNotificationsQueue() {
        return new Queue(LOCATION_NOTIFICATIONS_QUEUE, true);
    }

    @Bean
    public Binding locationNotificationsBinding(Queue locationNotificationsQueue, TopicExchange notificationExchange) {
        return BindingBuilder.bind(locationNotificationsQueue)
                .to(notificationExchange)
                .with(NOTIFICATION_PROCESSED_ROUTING_KEY);
    }

    /** Sends event payloads as JSON instead of Java-serialised bytes, so other services can read them. */
    @Bean
    public MessageConverter jsonMessageConverter() {
        return new JacksonJsonMessageConverter();
    }

    /**
     * Values come from the spring.rabbitmq.* properties, with defaults matching the local Docker container.
     */
    @Bean
    public ConnectionFactory rabbitConnectionFactory(
            @Value("${spring.rabbitmq.host:localhost}") String host,
            @Value("${spring.rabbitmq.port:5672}") int port,
            @Value("${spring.rabbitmq.username:guest}") String username,
            @Value("${spring.rabbitmq.password:guest}") String password) {
        var factory = new CachingConnectionFactory(host, port);
        factory.setUsername(username);
        factory.setPassword(password);
        return factory;
    }

    /** Declares every exchange, queue and binding on the broker when the connection opens. */
    @Bean
    public RabbitAdmin rabbitAdmin(ConnectionFactory connectionFactory) {
        return new RabbitAdmin(connectionFactory);
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory, MessageConverter jsonMessageConverter) {
        var template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(jsonMessageConverter);
        return template;
    }

    /** Needed so that @RabbitListener methods can run. */
    @Bean
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(ConnectionFactory connectionFactory) {
        var factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        return factory;
    }
}
