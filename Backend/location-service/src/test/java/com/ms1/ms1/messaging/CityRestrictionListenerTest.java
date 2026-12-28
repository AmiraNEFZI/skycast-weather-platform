package com.ms1.ms1.messaging;

import com.ms1.ms1.config.RabbitMQConfig;
import com.ms1.ms1.event.RestrictionDeletedEvent;
import com.ms1.ms1.event.RestrictionPublishedEvent;
import com.ms1.ms1.service.CityRestrictionService;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.support.converter.MessageConversionException;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.amqp.support.converter.SmartMessageConverter;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class CityRestrictionListenerTest {

    private final MessageConverter beanConverter = new RabbitMQConfig().jsonMessageConverter();
    private final SmartMessageConverter converter = (SmartMessageConverter) beanConverter;

    private static Message jsonMessage(String json, Class<?> inferredType) {
        var properties = new MessageProperties();
        properties.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        properties.setInferredArgumentType(inferredType);
        // Simulate MS2 sending its own Java class name as type id.
        properties.setHeader("__TypeId__", "tn.esprit.irrigation.event.RestrictionPublishedEvent");
        return new Message(json.getBytes(StandardCharsets.UTF_8), properties);
    }

    @Test
    void deserializesRestrictionPublishedIgnoringUnknownFieldsAndForeignTypeHeader() {
        String json = "{\"restrictionId\":42,\"villeId\":\"6\",\"villeNom\":\"Sfax\","
                + "\"dateDebut\":\"2026-12-27\",\"dateFin\":\"2026-12-31\","
                + "\"motif\":\"Sécheresse\",\"userIds\":[\"user1\",\"user2\"],"
                + "\"occurredAt\":\"2026-12-26T10:00:00Z\",\"extraField\":\"ignored\"}";

        RestrictionPublishedEvent event = (RestrictionPublishedEvent) converter.fromMessage(
                jsonMessage(json, RestrictionPublishedEvent.class), RestrictionPublishedEvent.class);

        assertThat(event.restrictionId()).isEqualTo(42L);
        assertThat(event.villeId()).isEqualTo("6");
        assertThat(event.villeNom()).isEqualTo("Sfax");
        assertThat(event.dateDebut()).isEqualTo(LocalDate.of(2026, 12, 27));
        assertThat(event.dateFin()).isEqualTo(LocalDate.of(2026, 12, 31));
        assertThat(event.motif()).isEqualTo("Sécheresse");
        assertThat(event.userIds()).containsExactly("user1", "user2");
        assertThat(event.occurredAt()).isEqualTo(Instant.parse("2026-12-26T10:00:00Z"));
    }

    @Test
    void deserializesRestrictionDeletedIgnoringUnknownFieldsAndForeignTypeHeader() {
        String json = "{\"restrictionId\":42,\"villeId\":\"6\","
                + "\"occurredAt\":\"2026-12-26T12:00:00Z\",\"extraField\":42}";

        RestrictionDeletedEvent event = (RestrictionDeletedEvent) converter.fromMessage(
                jsonMessage(json, RestrictionDeletedEvent.class), RestrictionDeletedEvent.class);

        assertThat(event.restrictionId()).isEqualTo(42L);
        assertThat(event.villeId()).isEqualTo("6");
        assertThat(event.occurredAt()).isEqualTo(Instant.parse("2026-12-26T12:00:00Z"));
    }

    @Test
    void malformedJsonIsRejectedByConversion() {
        Message message = jsonMessage("{not valid json", RestrictionPublishedEvent.class);

        assertThatThrownBy(() -> converter.fromMessage(message, RestrictionPublishedEvent.class))
                .isInstanceOf(MessageConversionException.class);
    }

    @Test
    void listenerDelegatesToRestrictionService() {
        CityRestrictionService service = mock(CityRestrictionService.class);
        CityRestrictionListener listener = new CityRestrictionListener(service);
        var published = new RestrictionPublishedEvent(42L, "6", "Sfax",
                LocalDate.of(2026, 12, 27), LocalDate.of(2026, 12, 31),
                "Sécheresse", List.of("user1"), Instant.parse("2026-12-26T10:00:00Z"));
        var deleted = new RestrictionDeletedEvent(42L, "6",
                Instant.parse("2026-12-26T12:00:00Z"));

        listener.onRestrictionPublished(published);
        listener.onRestrictionUpdated(published);
        listener.onRestrictionDeleted(deleted);

        verify(service, org.mockito.Mockito.times(2)).onRestrictionPublished(published);
        verify(service).onRestrictionDeleted(deleted);
    }

    @Test
    void validationFailuresPropagateSoContainerRejectsWithoutRequeue() {
        CityRestrictionService service = mock(CityRestrictionService.class);
        CityRestrictionListener listener = new CityRestrictionListener(service);
        var invalid = new RestrictionPublishedEvent(null, null, null, null, null, null, null, null);
        doThrow(new IllegalArgumentException("Restriction event restrictionId is required"))
                .when(service).onRestrictionPublished(invalid);

        assertThatThrownBy(() -> listener.onRestrictionPublished(invalid))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
