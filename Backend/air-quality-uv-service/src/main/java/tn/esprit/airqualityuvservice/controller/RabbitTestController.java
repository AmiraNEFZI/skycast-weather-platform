package tn.esprit.airqualityuvservice.controller;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import tn.esprit.airqualityuvservice.client.OpenMeteoClient;
import tn.esprit.airqualityuvservice.client.dto.OpenMeteoResponse;
import tn.esprit.airqualityuvservice.messaging.AirQualityEvent;
import tn.esprit.airqualityuvservice.messaging.AirQualityPublisher;

@RestController
@RequestMapping("/api/air-quality")
@ConditionalOnProperty(
        name = "skycast.rabbit-test.enabled",
        havingValue = "true"
)
public class RabbitTestController {

    private final AirQualityPublisher publisher;
    private final OpenMeteoClient openMeteoClient;

    public RabbitTestController(
            AirQualityPublisher publisher,
            OpenMeteoClient openMeteoClient) {
        this.publisher = publisher;
        this.openMeteoClient = openMeteoClient;
    }

    @PostMapping("/test-message")
    public String envoyerTest() {

        // Coordonnées de Tunis pour ce test
        OpenMeteoResponse response =
                openMeteoClient.getCurrentAirQuality(36.8065, 10.1815);

        if (response == null
                || response.getCurrent() == null
                || response.getCurrent().getTime() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Aucune mesure actuelle reçue depuis Open-Meteo"
            );
        }

        OpenMeteoResponse.Current mesures = response.getCurrent();

        // Le client existant demande les dates en GMT.
        String observeLe = LocalDateTime.parse(mesures.getTime())
                .toInstant(ZoneOffset.UTC)
                .toString();

        AirQualityEvent evenement = new AirQualityEvent(
                UUID.randomUUID().toString(),
                1L,
                observeLe,
                mesures.getUsAqi(),
                mesures.getPm25(),
                mesures.getPm10(),
                mesures.getUvIndex()
        );

        publisher.envoyerMesures(evenement);

        return "Mesures Open-Meteo de Tunis envoyées à RabbitMQ.";
    }
}