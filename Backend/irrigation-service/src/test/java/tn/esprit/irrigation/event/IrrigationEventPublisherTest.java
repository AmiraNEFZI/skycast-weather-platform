package tn.esprit.irrigation.event;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class IrrigationEventPublisherTest {

    private RabbitTemplate rabbitTemplate;
    private IrrigationEventPublisher publisher;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        rabbitTemplate = mock(RabbitTemplate.class);
        publisher = new IrrigationEventPublisher(rabbitTemplate);
        objectMapper = new ObjectMapper();
    }

    @Test
    void publierBilan_appelleRabbitTemplate() {
        publisher.publierBilan(123L, "user-456", "tunis", "Tunis", "Tomate", LocalDate.of(2024, 12, 15),
                5.2, 2.1, 4.8, 10.0, 25.5, 85);

        verify(rabbitTemplate, times(1)).send(anyString(), anyString(), any());
    }

    @Test
    void publierReserveBasse_appelleRabbitTemplate() {
        publisher.publierReserveBasse("user-789", 55L, "Parcelle Nord", 12.3, 15.0, 82, LocalDate.of(2024, 12, 20));

        verify(rabbitTemplate, times(1)).send(anyString(), anyString(), any());
    }

    @Test
    void publierRestriction_appelleRabbitTemplate() {
        String motif = "Sécheresse extrême";

        publisher.publierRestriction(42L, "sfax", "Sfax", LocalDate.of(2024, 12, 1), LocalDate.of(2024, 12, 31),
                motif, List.of("user1", "user2"));

        verify(rabbitTemplate, times(1)).send(anyString(), anyString(), any());
    }

    @Test
    void publierBilan_rabbitMQIndisponible_neLevePasException() {
        doThrow(new RuntimeException("Connection refused")).when(rabbitTemplate).send(anyString(), anyString(), any());

        // Ne doit PAS lever d'exception
        assertDoesNotThrow(() -> publisher.publierBilan(1L, "user", "ville", "Ville", "culture", LocalDate.now(),
                1.0, 2.0, 3.0, 4.0, 5.0, 50));
    }

    @Test
    void publierBilan_produitsJSONValide() throws Exception {
        // ArgumentCaptor typé explicitement pour la surcharge send(String, String, Message)
        ArgumentCaptor<String> exchangeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> routingKeyCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Message> messageCaptor = ArgumentCaptor.forClass(Message.class);

        publisher.publierBilan(123L, "user-456", "tunis", "Tunis", "Tomate", LocalDate.of(2024, 12, 15),
                5.2, 2.1, 4.8, 10.0, 25.5, 85);

        verify(rabbitTemplate).send(exchangeCaptor.capture(), routingKeyCaptor.capture(), messageCaptor.capture());

        // Vérifier l'exchange et routing key
        assertEquals("skycast.events", exchangeCaptor.getValue());
        assertEquals("irrigation.bilan.computed", routingKeyCaptor.getValue());

        // Vérifier le Message
        Message message = messageCaptor.getValue();
        assertEquals("application/json", message.getMessageProperties().getContentType());
        assertEquals("UTF-8", message.getMessageProperties().getContentEncoding());

        // Vérifier le JSON
        String json = new String(message.getBody(), java.nio.charset.StandardCharsets.UTF_8);
        Map<String, Object> payload = objectMapper.readValue(json, Map.class);

        assertEquals(123, payload.get("parcelleId"));
        assertEquals("user-456", payload.get("userId"));
        assertEquals("tunis", payload.get("villeId"));
        assertEquals("Tunis", payload.get("villeNom"));  // Vérification villeNom ajoutée
        assertEquals("Tomate", payload.get("culture"));
        assertEquals("2024-12-15", payload.get("date"));
        assertEquals(5.2, (Double) payload.get("et0Mm"), 0.01);
        assertEquals(2.1, (Double) payload.get("pluieMm"), 0.01);
        assertEquals(4.8, (Double) payload.get("etcMm"), 0.01);
        assertEquals(10.0, (Double) payload.get("irrigationMm"), 0.01);
        assertEquals(25.5, (Double) payload.get("reserveMm"), 0.01);
        assertEquals(85, payload.get("tauxRemplissage"));
        assertNotNull(payload.get("occurredAt"));
        assertTrue(payload.get("occurredAt").toString().contains("T"));
    }

    @Test
    void publierRestriction_avecMotifContientGuillemets_produitsJSONValide() throws Exception {
        ArgumentCaptor<Message> messageCaptor = ArgumentCaptor.forClass(Message.class);
        String motifAvecGuillemets = "Sécheresse \"extrême\" en cours";

        publisher.publierRestriction(42L, "sfax", "Sfax", LocalDate.of(2024, 12, 1), LocalDate.of(2024, 12, 31),
                motifAvecGuillemets, List.of("user1", "user2"));

        verify(rabbitTemplate).send(anyString(), anyString(), messageCaptor.capture());

        Message message = messageCaptor.getValue();
        assertEquals("application/json", message.getMessageProperties().getContentType());

        String json = new String(message.getBody(), java.nio.charset.StandardCharsets.UTF_8);
        Map<String, Object> payload = objectMapper.readValue(json, Map.class);

        assertEquals(42, payload.get("restrictionId"));
        assertEquals("sfax", payload.get("villeId"));
        assertEquals("Sfax", payload.get("villeNom"));  // Vérification villeNom ajoutée
        assertEquals("2024-12-01", payload.get("dateDebut"));
        assertEquals("2024-12-31", payload.get("dateFin"));
        assertEquals(motifAvecGuillemets, payload.get("motif")); // Guillemets correctement échappés
        assertEquals(List.of("user1", "user2"), payload.get("userIds"));
        assertNotNull(payload.get("occurredAt"));
    }

    @Test
    void publierRestrictionMiseAJour_utiliseRoutingKeyUpdated() throws Exception {
        ArgumentCaptor<String> routingKeyCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Message> messageCaptor = ArgumentCaptor.forClass(Message.class);

        publisher.publierRestrictionMiseAJour(42L, "6", "Sfax",
                LocalDate.of(2024, 12, 1), LocalDate.of(2024, 12, 31), "Nouveau motif");

        verify(rabbitTemplate).send(eq("skycast.events"), routingKeyCaptor.capture(), messageCaptor.capture());
        assertEquals("irrigation.restriction.updated", routingKeyCaptor.getValue());

        String json = new String(messageCaptor.getValue().getBody(), java.nio.charset.StandardCharsets.UTF_8);
        Map<String, Object> payload = objectMapper.readValue(json, Map.class);
        assertEquals(42, payload.get("restrictionId"));
        assertEquals("6", payload.get("villeId"));
        assertEquals("Sfax", payload.get("villeNom"));
        assertEquals("2024-12-01", payload.get("dateDebut"));
        assertEquals("2024-12-31", payload.get("dateFin"));
        assertEquals("Nouveau motif", payload.get("motif"));
        assertNull(payload.get("userIds"));
        assertNotNull(payload.get("occurredAt"));
    }

    @Test
    void publierRestrictionSupprimee_utiliseRoutingKeyDeleted() throws Exception {
        ArgumentCaptor<String> routingKeyCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Message> messageCaptor = ArgumentCaptor.forClass(Message.class);

        publisher.publierRestrictionSupprimee(42L, "6");

        verify(rabbitTemplate).send(eq("skycast.events"), routingKeyCaptor.capture(), messageCaptor.capture());
        assertEquals("irrigation.restriction.deleted", routingKeyCaptor.getValue());

        String json = new String(messageCaptor.getValue().getBody(), java.nio.charset.StandardCharsets.UTF_8);
        Map<String, Object> payload = objectMapper.readValue(json, Map.class);
        assertEquals(42, payload.get("restrictionId"));
        assertEquals("6", payload.get("villeId"));
        assertNotNull(payload.get("occurredAt"));
    }
}
