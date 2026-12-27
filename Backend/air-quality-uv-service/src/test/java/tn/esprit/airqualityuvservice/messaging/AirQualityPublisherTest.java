package tn.esprit.airqualityuvservice.messaging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class AirQualityPublisherTest {

    @Test
    void publieDuJsonSurLeBonExchange() throws Exception {

        RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);
        ObjectMapper objectMapper = new ObjectMapper();

        AirQualityPublisher publisher =
                new AirQualityPublisher(rabbitTemplate, objectMapper);

        AirQualityEvent evenement = new AirQualityEvent(
                "event-test-1",
                1L,
                "2026-12-27T13:00:00Z",
                55,
                12.5,
                20.0,
                1.5
        );

        publisher.envoyerMesures(evenement);

        ArgumentCaptor<Message> messageCaptor =
                ArgumentCaptor.forClass(Message.class);

        verify(rabbitTemplate).send(
                eq("skycast.events"),
                eq("air-quality.updated"),
                messageCaptor.capture()
        );

        Message message = messageCaptor.getValue();

        assertEquals(
                "application/json",
                message.getMessageProperties().getContentType()
        );
        assertEquals(
                "UTF-8",
                message.getMessageProperties().getContentEncoding()
        );

        JsonNode json = objectMapper.readTree(message.getBody());

        assertEquals("event-test-1", json.get("eventId").asText());
        assertEquals(1L, json.get("localisationId").asLong());
        assertEquals(55, json.get("usAqi").asInt());
        assertEquals(1.5, json.get("uvIndex").asDouble());
    }
}