package com.ms1.ms1.messaging;

import com.ms1.ms1.event.CityStoredEvent;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.math.BigDecimal;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class CityEventPublisherTest {

    private final RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);
    private final CityEventPublisher publisher = new CityEventPublisher(rabbitTemplate);

    private final CityStoredEvent event = new CityStoredEvent(
            1L, 2988507L, "Paris", "FR", "Europe/Paris",
            new BigDecimal("48.85341"), new BigDecimal("2.34880"));

    @Test
    void publishesToLocationExchangeWithCityStoredRoutingKey() {
        publisher.onCityStored(event);

        verify(rabbitTemplate).convertAndSend(eq("location.events"), eq("location.city.stored"), eq(event));
    }

    @Test
    void brokerFailureDoesNotThrow() {
        doThrow(new AmqpConnectException(new RuntimeException("broker down")))
                .when(rabbitTemplate).convertAndSend(any(String.class), any(String.class), any(Object.class));

        publisher.onCityStored(event);
    }
}
