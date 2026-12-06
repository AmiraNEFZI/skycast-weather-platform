package tn.esprit.airqualityuvservice.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

@Service
public class AirQualityPublisher {

    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;

    public AirQualityPublisher(
            RabbitTemplate rabbitTemplate,
            ObjectMapper objectMapper) {
        this.rabbitTemplate = rabbitTemplate;
        this.objectMapper = objectMapper;
    }

    public void envoyerMesures(AirQualityEvent evenement) {
        try {
            String json = objectMapper.writeValueAsString(evenement);

            rabbitTemplate.convertAndSend(
                    "skycast.exchange",
                    "air-quality.updated",
                    json
            );

            System.out.println("Mesures envoyées : " + json);

        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException(
                    "Impossible de convertir les mesures en JSON", e);
        }
    }
}