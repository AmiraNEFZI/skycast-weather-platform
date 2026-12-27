package com.ms1.ms1.messaging;

import com.ms1.ms1.config.RabbitMQConfig;
import com.ms1.ms1.event.AlertCancelledEvent;
import com.ms1.ms1.event.AlertIssuedEvent;
import com.ms1.ms1.service.CityAlertService;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.support.converter.MessageConversionException;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.amqp.support.converter.SmartMessageConverter;

import java.nio.charset.StandardCharsets;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class CityAlertListenerTest {

    private final MessageConverter beanConverter = new RabbitMQConfig().jsonMessageConverter();
    private final SmartMessageConverter converter = (SmartMessageConverter) beanConverter;

    private static Message jsonMessage(String json, Class<?> inferredType) {
        var properties = new MessageProperties();
        properties.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        properties.setInferredArgumentType(inferredType);
        // Simulate MS5 sending its own Java class name as type id.
        properties.setHeader("__TypeId__", "com.ms5.alert.SomeForeignEvent");
        return new Message(json.getBytes(StandardCharsets.UTF_8), properties);
    }

    @Test
    void deserializesAlertIssuedIgnoringUnknownFieldsAndForeignTypeHeader() {
        String json = "{\"alertId\":101,\"cityId\":6,\"villeId\":\"6\",\"cityName\":\"Sfax\","
                + "\"alertType\":\"HEATWAVE\",\"severity\":\"HIGH\",\"title\":\"Canicule\","
                + "\"message\":\"Temperatures > 40 C\",\"occurredAt\":\"2026-12-26T10:00:00Z\","
                + "\"extraField\":\"ignored\"}";

        AlertIssuedEvent event = (AlertIssuedEvent) converter.fromMessage(
                jsonMessage(json, AlertIssuedEvent.class), AlertIssuedEvent.class);

        assertThat(event.alertId()).isEqualTo(101L);
        assertThat(event.cityId()).isEqualTo(6L);
        assertThat(event.villeId()).isEqualTo("6");
        assertThat(event.cityName()).isEqualTo("Sfax");
        assertThat(event.alertType()).isEqualTo("HEATWAVE");
        assertThat(event.severity()).isEqualTo("HIGH");
        assertThat(event.title()).isEqualTo("Canicule");
        assertThat(event.message()).isEqualTo("Temperatures > 40 C");
        assertThat(event.occurredAt()).isEqualTo(Instant.parse("2026-12-26T10:00:00Z"));
    }

    @Test
    void deserializesAlertCancelledIgnoringUnknownFieldsAndForeignTypeHeader() {
        String json = "{\"alertId\":101,\"cityId\":6,\"villeId\":\"6\","
                + "\"reason\":\"levee\",\"occurredAt\":\"2026-12-26T12:00:00Z\","
                + "\"extraField\":42}";

        AlertCancelledEvent event = (AlertCancelledEvent) converter.fromMessage(
                jsonMessage(json, AlertCancelledEvent.class), AlertCancelledEvent.class);

        assertThat(event.alertId()).isEqualTo(101L);
        assertThat(event.cityId()).isEqualTo(6L);
        assertThat(event.villeId()).isEqualTo("6");
        assertThat(event.reason()).isEqualTo("levee");
        assertThat(event.occurredAt()).isEqualTo(Instant.parse("2026-12-26T12:00:00Z"));
    }

    @Test
    void malformedJsonIsRejectedByConversion() {
        Message message = jsonMessage("{not valid json", AlertIssuedEvent.class);

        assertThatThrownBy(() -> converter.fromMessage(message, AlertIssuedEvent.class))
                .isInstanceOf(MessageConversionException.class);
    }

    @Test
    void invalidInstantIsRejectedByConversion() {
        String json = "{\"alertId\":101,\"cityId\":6,\"alertType\":\"HEATWAVE\","
                + "\"severity\":\"HIGH\",\"occurredAt\":\"not-a-date\"}";
        Message message = jsonMessage(json, AlertIssuedEvent.class);

        assertThatThrownBy(() -> converter.fromMessage(message, AlertIssuedEvent.class))
                .isInstanceOf(MessageConversionException.class);
    }

    @Test
    void listenerDelegatesToAlertService() {
        CityAlertService service = mock(CityAlertService.class);
        CityAlertListener listener = new CityAlertListener(service);
        var issued = new AlertIssuedEvent(101L, 6L, "6", null,
                "HEATWAVE", "HIGH", null, null, Instant.parse("2026-12-26T10:00:00Z"));
        var cancelled = new AlertCancelledEvent(101L, 6L, "6", "levee",
                Instant.parse("2026-12-26T12:00:00Z"));

        listener.onAlertIssued(issued);
        listener.onAlertCancelled(cancelled);

        verify(service).onAlertIssued(issued);
        verify(service).onAlertCancelled(cancelled);
    }

    @Test
    void validationFailuresPropagateSoContainerRejectsWithoutRequeue() {
        CityAlertService service = mock(CityAlertService.class);
        CityAlertListener listener = new CityAlertListener(service);
        var invalid = new AlertIssuedEvent(null, null, null, null, null, null, null, null, null);
        doThrow(new IllegalArgumentException("Alert event alertId is required"))
                .when(service).onAlertIssued(invalid);

        assertThatThrownBy(() -> listener.onAlertIssued(invalid))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
