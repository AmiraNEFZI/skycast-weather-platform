package tn.esprit.irrigation.event;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import tn.esprit.irrigation.config.RabbitMQConfig;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IrrigationEventPublisherTest {

    @Mock
    private RabbitTemplate rabbitTemplate;

    @InjectMocks
    private IrrigationEventPublisher publisher;

    @Test
    void publier_quandRabbitMQLeveException_neLevePasException() {
        // Given
        doThrow(new AmqpException("Connection refused"))
                .when(rabbitTemplate)
                .convertAndSend(anyString(), anyString(), anyString());

        // When & Then
        assertThatCode(() -> publisher.publier("test.key", "test message"))
                .doesNotThrowAnyException();
        
        verify(rabbitTemplate, times(1))
                .convertAndSend(RabbitMQConfig.EXCHANGE, "test.key", "test message");
    }

    @Test
    void publierRestriction_avecMotifAvecGuillemets_envoieJSONEchappe() {
        // Given
        ArgumentCaptor<String> exchangeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> routingKeyCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> messageCaptor = ArgumentCaptor.forClass(String.class);

        // When
        publisher.publierRestriction(
                5L, 
                "sfax", 
                LocalDate.of(2026, 12, 5), 
                LocalDate.of(2027, 1, 4), 
                "Sécheresse \"sévère\"", 
                List.of("demo-user", "u-77")
        );

        // Then
        verify(rabbitTemplate).convertAndSend(
                exchangeCaptor.capture(), 
                routingKeyCaptor.capture(), 
                messageCaptor.capture()
        );

        assertThat(exchangeCaptor.getValue()).isEqualTo(RabbitMQConfig.EXCHANGE);
        assertThat(routingKeyCaptor.getValue()).isEqualTo(IrrigationEventPublisher.RK_RESTRICTION);
        
        String json = messageCaptor.getValue();
        assertThat(json).contains("\"restrictionId\":5");
        assertThat(json).contains("\"villeId\":\"sfax\"");
        assertThat(json).contains("\"motif\":\"Sécheresse \\\"sévère\\\"\"");
        assertThat(json).contains("\"userIds\":[\"demo-user\",\"u-77\"]");
        assertThat(json).contains("\"dateDebut\":\"2026-12-05\"");
        assertThat(json).contains("\"dateFin\":\"2027-01-04\"");
    }

    @Test
    void json_avecDoubleNaN_retourneNull() {
        // When
        String result = IrrigationEventPublisher.json("a", Double.NaN);

        // Then
        assertThat(result).isEqualTo("{\"a\":null}");
    }

    @Test
    void json_avecDoubleInfinity_retourneNull() {
        // When
        String positiveInfinity = IrrigationEventPublisher.json("b", Double.POSITIVE_INFINITY);
        String negativeInfinity = IrrigationEventPublisher.json("c", Double.NEGATIVE_INFINITY);

        // Then
        assertThat(positiveInfinity).isEqualTo("{\"b\":null}");
        assertThat(negativeInfinity).isEqualTo("{\"c\":null}");
    }

    @Test
    void json_avecValeurNull_retourneNull() {
        // When
        String result = IrrigationEventPublisher.json("test", null);

        // Then
        assertThat(result).isEqualTo("{\"test\":null}");
    }

    @Test
    void json_avecChaineSpeciale_echappeCorrectement() {
        // When
        String result = IrrigationEventPublisher.json("msg", "Test \"quoted\" and \\ backslash");

        // Then
        assertThat(result).isEqualTo("{\"msg\":\"Test \\\"quoted\\\" and \\\\ backslash\"}");
    }
}
