package com.ms1.ms1.config;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;

import static org.assertj.core.api.Assertions.assertThat;

class RabbitMQConfigTest {

    private final RabbitMQConfig config = new RabbitMQConfig();

    @Test
    void declaresTheSingleSharedSkycastEventsExchange() {
        TopicExchange exchange = config.skycastExchange();

        assertThat(exchange.getName()).isEqualTo("skycast.events");
        assertThat(exchange.isDurable()).isTrue();
        assertThat(exchange.isAutoDelete()).isFalse();
    }

    @Test
    void ownsOnlyItsDurableNotificationsQueueBoundToNotificationProcessed() {
        TopicExchange exchange = config.skycastExchange();
        Queue queue = config.locationNotificationsQueue();
        Binding binding = config.locationNotificationsBinding(queue, exchange);

        assertThat(queue.getName()).isEqualTo("location.notifications");
        assertThat(queue.isDurable()).isTrue();
        assertThat(binding.getExchange()).isEqualTo("skycast.events");
        assertThat(binding.getDestination()).isEqualTo("location.notifications");
        assertThat(binding.getRoutingKey()).isEqualTo("notification.processed");
    }

    @Test
    void ownsDurableQueuesForMs5AlertLifecycleEvents() {
        TopicExchange exchange = config.skycastExchange();

        Queue issued = config.locationAlertIssuedQueue();
        Binding issuedBinding = config.locationAlertIssuedBinding(issued, exchange);
        assertThat(issued.getName()).isEqualTo("location.alerts.issued");
        assertThat(issued.isDurable()).isTrue();
        assertThat(issuedBinding.getExchange()).isEqualTo("skycast.events");
        assertThat(issuedBinding.getDestination()).isEqualTo("location.alerts.issued");
        assertThat(issuedBinding.getRoutingKey()).isEqualTo("alert.issued");

        Queue cancelled = config.locationAlertCancelledQueue();
        Binding cancelledBinding = config.locationAlertCancelledBinding(cancelled, exchange);
        assertThat(cancelled.getName()).isEqualTo("location.alerts.cancelled");
        assertThat(cancelled.isDurable()).isTrue();
        assertThat(cancelledBinding.getExchange()).isEqualTo("skycast.events");
        assertThat(cancelledBinding.getDestination()).isEqualTo("location.alerts.cancelled");
        assertThat(cancelledBinding.getRoutingKey()).isEqualTo("alert.cancelled");
    }

    @Test
    void publishesAndConsumesJsonWithJackson() {
        assertThat(config.jsonMessageConverter()).isInstanceOf(JacksonJsonMessageConverter.class);
    }
}
