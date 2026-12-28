package tn.esprit.airqualityuvservice.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import tn.esprit.airqualityuvservice.config.RabbitMQConfig;

import java.nio.charset.StandardCharsets;

@Service
public class AirQualityPublisher {

    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;
    private static final Logger log =
            LoggerFactory.getLogger(AirQualityPublisher.class);

    public AirQualityPublisher(
            RabbitTemplate rabbitTemplate,
            ObjectMapper objectMapper) {
        this.rabbitTemplate = rabbitTemplate ;
        this.objectMapper = objectMapper;
    }

    public void envoyerMesures(AirQualityEvent evenement) {
        try {
            // Transformer l'événement en JSON.
            String json = objectMapper.writeValueAsString(evenement);

            // Construire un message AMQP contenant du JSON en UTF-8.
            Message message = MessageBuilder
                    .withBody(json.getBytes(StandardCharsets.UTF_8))
                    .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                    .setContentEncoding(StandardCharsets.UTF_8.name())
                    .build();

            rabbitTemplate.send(
                    RabbitMQConfig.EXCHANGE,
                    RabbitMQConfig.AIR_QUALITY_UPDATED_KEY,
                    message
            );

            log.info(
                    "Publication AQI/UV demandée pour la ville {}",
                    evenement.localisationId()
            );

        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException(
                    "Impossible de convertir les mesures en JSON", e
            );
        } catch (Exception e) {
            // Team contract: a broker outage must never fail the air-quality sync.
            log.warn(
                    "Publication AQI/UV impossible pour la ville {} : {}",
                    evenement.localisationId(),
                    e.getMessage()
            );
        }
    }
}