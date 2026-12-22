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
    void publishesAndConsumesJsonWithJackson() {
        assertThat(config.jsonMessageConverter()).isInstanceOf(JacksonJsonMessageConverter.class);
    }
}
