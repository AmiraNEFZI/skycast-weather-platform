package com.ms1.ms1.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.annotation.EnableRabbit;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.JacksonJavaTypeMapper;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * SkyCast event architecture (RabbitMQ), MS1 side.
 *
 * <p>There is ONE topic exchange shared by every microservice: {@code skycast.events}.
 * MS1 publishes {@code location.city.stored} and {@code location.deleted} there. Each service
 * declares its own queue and binds it to the routing key it cares about; MS1 must never declare
 * the queues of MS2/MS3/MS4/MS5/MS7.</p>
 *
 * <p>MS1 also consumes MS5's replies on its own queue {@code location.notifications}, bound to
 * {@code skycast.events} with the routing key {@code notification.processed}.</p>
 */
@Configuration
@EnableRabbit
public class RabbitMQConfig {

    /** The single exchange shared by all SkyCast microservices. */
    public static final String EXCHANGE = "skycast.events";

    // MS1 -> other services
    public static final String CITY_STORED_ROUTING_KEY = "location.city.stored";
    public static final String LOCATION_DELETED_ROUTING_KEY = "location.deleted";

    // MS5 -> MS1
    public static final String NOTIFICATION_PROCESSED_ROUTING_KEY = "notification.processed";
    public static final String LOCATION_NOTIFICATIONS_QUEUE = "location.notifications";

    // MS5 (alerts/notifications) -> MS1 (city alert read model)
    public static final String ALERT_ISSUED_ROUTING_KEY = "alert.issued";
    public static final String ALERT_CANCELLED_ROUTING_KEY = "alert.cancelled";
    public static final String LOCATION_ALERT_ISSUED_QUEUE = "location.alerts.issued";
    public static final String LOCATION_ALERT_CANCELLED_QUEUE = "location.alerts.cancelled";

    // MS2 (irrigation) -> MS1 (irrigation restriction read model)
    public static final String RESTRICTION_PUBLISHED_ROUTING_KEY = "irrigation.restriction.published";
    public static final String RESTRICTION_UPDATED_ROUTING_KEY = "irrigation.restriction.updated";
    public static final String RESTRICTION_DELETED_ROUTING_KEY = "irrigation.restriction.deleted";
    public static final String LOCATION_RESTRICTIONS_PUBLISHED_QUEUE = "location.restrictions.published";
    public static final String LOCATION_RESTRICTIONS_UPDATED_QUEUE = "location.restrictions.updated";
    public static final String LOCATION_RESTRICTIONS_DELETED_QUEUE = "location.restrictions.deleted";

    @Bean
    public TopicExchange skycastExchange() {
        // durable=true, autoDelete=false: identical declaration in every service.
        return new TopicExchange(EXCHANGE, true, false);
    }

    /** Queue MS1 reads MS5's replies from. */
    @Bean
    public Queue locationNotificationsQueue() {
        return QueueBuilder.durable(LOCATION_NOTIFICATIONS_QUEUE).build();
    }

    @Bean
    public Binding locationNotificationsBinding(Queue locationNotificationsQueue, TopicExchange skycastExchange) {
        return BindingBuilder.bind(locationNotificationsQueue)
                .to(skycastExchange)
                .with(NOTIFICATION_PROCESSED_ROUTING_KEY);
    }

    /** Queue MS1 reads {@code alert.issued} events from MS5. */
    @Bean
    public Queue locationAlertIssuedQueue() {
        return QueueBuilder.durable(LOCATION_ALERT_ISSUED_QUEUE).build();
    }

    @Bean
    public Binding locationAlertIssuedBinding(Queue locationAlertIssuedQueue, TopicExchange skycastExchange) {
        return BindingBuilder.bind(locationAlertIssuedQueue)
                .to(skycastExchange)
                .with(ALERT_ISSUED_ROUTING_KEY);
    }

    /** Queue MS1 reads {@code alert.cancelled} events from MS5. */
    @Bean
    public Queue locationAlertCancelledQueue() {
        return QueueBuilder.durable(LOCATION_ALERT_CANCELLED_QUEUE).build();
    }

    @Bean
    public Binding locationAlertCancelledBinding(Queue locationAlertCancelledQueue, TopicExchange skycastExchange) {
        return BindingBuilder.bind(locationAlertCancelledQueue)
                .to(skycastExchange)
                .with(ALERT_CANCELLED_ROUTING_KEY);
    }

    /** Queue MS1 reads {@code irrigation.restriction.published} events from MS2. */
    @Bean
    public Queue locationRestrictionsPublishedQueue() {
        return QueueBuilder.durable(LOCATION_RESTRICTIONS_PUBLISHED_QUEUE).build();
    }

    @Bean
    public Binding locationRestrictionsPublishedBinding(
            Queue locationRestrictionsPublishedQueue, TopicExchange skycastExchange) {
        return BindingBuilder.bind(locationRestrictionsPublishedQueue)
                .to(skycastExchange)
                .with(RESTRICTION_PUBLISHED_ROUTING_KEY);
    }

    /** Queue MS1 reads {@code irrigation.restriction.updated} events from MS2. */
    @Bean
    public Queue locationRestrictionsUpdatedQueue() {
        return QueueBuilder.durable(LOCATION_RESTRICTIONS_UPDATED_QUEUE).build();
    }

    @Bean
    public Binding locationRestrictionsUpdatedBinding(
            Queue locationRestrictionsUpdatedQueue, TopicExchange skycastExchange) {
        return BindingBuilder.bind(locationRestrictionsUpdatedQueue)
                .to(skycastExchange)
                .with(RESTRICTION_UPDATED_ROUTING_KEY);
    }

    /** Queue MS1 reads {@code irrigation.restriction.deleted} events from MS2. */
    @Bean
    public Queue locationRestrictionsDeletedQueue() {
        return QueueBuilder.durable(LOCATION_RESTRICTIONS_DELETED_QUEUE).build();
    }

    @Bean
    public Binding locationRestrictionsDeletedBinding(
            Queue locationRestrictionsDeletedQueue, TopicExchange skycastExchange) {
        return BindingBuilder.bind(locationRestrictionsDeletedQueue)
                .to(skycastExchange)
                .with(RESTRICTION_DELETED_ROUTING_KEY);
    }

    /** Sends event payloads as JSON instead of Java-serialised bytes, so other services can read them. */
    @Bean
    public MessageConverter jsonMessageConverter() {
        var converter = new JacksonJsonMessageConverter();
        // Contract rule 5: always deserialize with MS1's own DTO type, never the sender's Java class name.
        converter.setTypePrecedence(JacksonJavaTypeMapper.TypePrecedence.INFERRED);
        converter.setAlwaysConvertToInferredType(true);
        return converter;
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
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(
            ConnectionFactory connectionFactory, MessageConverter jsonMessageConverter) {
        var factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(jsonMessageConverter);
        // Contract rule 6: reject invalid messages without requeue. Set explicitly because this
        // custom factory replaces Spring Boot's auto-configured listener container factory.
        factory.setDefaultRequeueRejected(false);
        return factory;
    }
}
