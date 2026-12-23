package com.ms1.ms1.messaging;

import com.ms1.ms1.config.RabbitMQConfig;
import com.ms1.ms1.event.NotificationProcessedEvent;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.amqp.support.converter.MessageConversionException;
import org.springframework.amqp.support.converter.SmartMessageConverter;

import java.nio.charset.StandardCharsets;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NotificationReplyListenerTest {

    private final MessageConverter beanConverter = new RabbitMQConfig().jsonMessageConverter();
    private final SmartMessageConverter converter = (SmartMessageConverter) beanConverter;
    private final NotificationReplyListener listener = new NotificationReplyListener();

    @Test
    void deserializesNotificationProcessedIgnoringUnknownFieldsAndForeignTypeHeader() {
        var properties = new MessageProperties();
        properties.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        properties.setInferredArgumentType(NotificationProcessedEvent.class);
        // Simulate MS5 sending its own Java class name as type id.
        properties.setHeader("__TypeId__", "com.ms5.notification.SomeOtherReply");
        String json = "{\"cityId\":6,\"villeId\":\"6\",\"status\":\"processed\","
                + "\"occurredAt\":\"2026-12-20T10:00:00Z\",\"extraField\":\"ignored\"}";
        var message = new Message(json.getBytes(StandardCharsets.UTF_8), properties);

        NotificationProcessedEvent event = (NotificationProcessedEvent)
                converter.fromMessage(message, NotificationProcessedEvent.class);

        assertThat(event.cityId()).isEqualTo(6L);
        assertThat(event.villeId()).isEqualTo("6");
        assertThat(event.status()).isEqualTo("processed");
        assertThat(event.occurredAt()).isEqualTo(Instant.parse("2026-12-20T10:00:00Z"));
    }

    @Test
    void malformedJsonIsRejectedByConversion() {
        var properties = new MessageProperties();
        properties.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        properties.setInferredArgumentType(NotificationProcessedEvent.class);
        var message = new Message("{not valid json".getBytes(StandardCharsets.UTF_8), properties);

        assertThatThrownBy(() -> converter.fromMessage(message, NotificationProcessedEvent.class))
                .isInstanceOf(MessageConversionException.class);
    }

    @Test
    void listenerHandlesContractPayload() {
        var event = new NotificationProcessedEvent(
                6L, "6", "processed", Instant.parse("2026-12-20T10:00:00Z"));

        listener.onNotificationProcessed(event);
    }
}
