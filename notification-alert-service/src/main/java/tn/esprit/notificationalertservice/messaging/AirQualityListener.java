package tn.esprit.notificationalertservice.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class AirQualityListener {

    private final ObjectMapper objectMapper;

    public AirQualityListener(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @RabbitListener(queues = "skycast.air-quality.alerts")
    public void recevoirMessage(String json) {
        try {
            AirQualityEvent evenement =
                    objectMapper.readValue(json, AirQualityEvent.class);

            System.out.println("Ville reçue : "
                    + evenement.localisationId());
            System.out.println("AQI reçu : " + evenement.usAqi());
            System.out.println("UV reçu : " + evenement.uvIndex());

        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException(
                    "Message de qualité de l'air invalide", e);
        }
    }
}