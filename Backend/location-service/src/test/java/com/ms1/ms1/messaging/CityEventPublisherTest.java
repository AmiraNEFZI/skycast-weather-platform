package com.ms1.ms1.messaging;

import com.ms1.ms1.event.CityStoredEvent;
import com.ms1.ms1.event.LocationDeletedEvent;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class CityEventPublisherTest {

    private final RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);
    private final CityEventPublisher publisher = new CityEventPublisher(rabbitTemplate);

    private final CityStoredEvent storedEvent = new CityStoredEvent(
            1L, "1", "Paris", Instant.parse("2026-12-19T10:15:30Z"),
            2988507L, "FR", "Europe/Paris",
            new BigDecimal("48.85341"), new BigDecimal("2.34880"));

    @Test
    void publishesToSkycastExchangeWithCityStoredRoutingKey() {
        publisher.onCityStored(storedEvent);

        verify(rabbitTemplate).convertAndSend(eq("skycast.events"), eq("location.city.stored"), eq(storedEvent));
    }

    @Test
    void publishesRichLocationDeletedPayload() {
        var deletedEvent = new LocationDeletedEvent(
                7L, "7", "Sfax", Instant.parse("2026-12-19T10:15:30Z"));

        publisher.onLocationDeleted(deletedEvent);

        verify(rabbitTemplate).convertAndSend(eq("skycast.events"), eq("location.deleted"), eq(deletedEvent));
    }

    @Test
    void brokerFailureDoesNotThrow() {
        doThrow(new AmqpConnectException(new RuntimeException("broker down")))
                .when(rabbitTemplate).convertAndSend(any(String.class), any(String.class), any(Object.class));

        publisher.onCityStored(storedEvent);
    }

    @Test
    void locationDeletedPayloadIsJsonWithIsoInstantAndNumericStringVilleId() {
        var event = new LocationDeletedEvent(
                12L, "12", "Sfax", Instant.parse("2026-12-19T10:15:30Z"));
        var converter = new JacksonJsonMessageConverter();

        var message = converter.toMessage(event, new MessageProperties());
        String body = new String(message.getBody(), StandardCharsets.UTF_8);

        assertThat(body)
                .contains("\"cityId\":12")
                .contains("\"villeId\":\"12\"")
                .contains("\"cityName\":\"Sfax\"")
                .contains("\"occurredAt\":\"2026-12-19T10:15:30Z\"");
        assertThat(message.getMessageProperties().getContentType()).isEqualTo("application/json");
    }

    @Test
    void cityStoredPayloadCarriesContractFieldsAsJson() {
        var converter = new JacksonJsonMessageConverter();

        var message = converter.toMessage(storedEvent, new MessageProperties());
        String body = new String(message.getBody(), StandardCharsets.UTF_8);

        assertThat(body)
                .contains("\"cityId\":1")
                .contains("\"villeId\":\"1\"")
                .contains("\"cityName\":\"Paris\"")
                .contains("\"occurredAt\":\"2026-12-19T10:15:30Z\"")
                .contains("\"name\":\"Paris\"")
                .contains("\"openMeteoId\":2988507");
        assertThat(message.getMessageProperties().getContentType()).isEqualTo("application/json");
    }
}
