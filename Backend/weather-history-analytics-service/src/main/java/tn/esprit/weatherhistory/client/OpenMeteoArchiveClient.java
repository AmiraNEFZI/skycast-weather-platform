package tn.esprit.weatherhistory.client;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tn.esprit.weatherhistory.client.dto.OpenMeteoArchiveResponse;

import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * Client pour l'API Open-Meteo Archive (https://archive-api.open-meteo.com)
 * Gratuite, sans clé, données historiques depuis 1940.
 * 
 * Documentation : https://open-meteo.com/en/docs/historical-weather-api
 */
@Component
@Slf4j
public class OpenMeteoArchiveClient {

    private final RestClient restClient;
    private final String baseUrl;
    private final int maxDays;

    public OpenMeteoArchiveClient(
            RestClient.Builder builder,
            @Value("${openmeteo.archive.base-url}") String baseUrl,
            @Value("${openmeteo.archive.max-days}") int maxDays) {
        
        this.baseUrl = baseUrl;
        this.maxDays = maxDays;
        this.restClient = builder.build();
    }

    /**
     * Récupérer les données météo historiques pour une localisation
     * 
     * @param latitude Latitude de la ville
     * @param longitude Longitude de la ville
     * @param startDate Date de début (incluse)
     * @param endDate Date de fin (incluse)
     * @return Réponse avec séries journalières
     * @throws RestClientException Si l'API est injoignable ou timeout
     * @throws IllegalArgumentException Si la période dépasse maxDays
     */
    public OpenMeteoArchiveResponse fetchHistoricalData(
            double latitude,
            double longitude,
            LocalDate startDate,
            LocalDate endDate) {
        
        // Validation période
        long days = java.time.temporal.ChronoUnit.DAYS.between(startDate, endDate) + 1;
        if (days > maxDays) {
            throw new IllegalArgumentException(
                    String.format("La période demandée (%d jours) dépasse la limite de %d jours", days, maxDays));
        }

        DateTimeFormatter formatter = DateTimeFormatter.ISO_LOCAL_DATE;
        String url = String.format(
                "%s?latitude=%.6f&longitude=%.6f&start_date=%s&end_date=%s&daily=temperature_2m_max,temperature_2m_min,temperature_2m_mean,precipitation_sum,wind_speed_10m_max&timezone=UTC",
                baseUrl,
                latitude,
                longitude,
                startDate.format(formatter),
                endDate.format(formatter)
        );

        log.info("Appel Open-Meteo Archive : lat={}, lon={}, {} -> {}", 
                 latitude, longitude, startDate, endDate);

        try {
            JsonNode response = restClient.get()
                    .uri(url)
                    .retrieve()
                    .body(JsonNode.class);
            return parseResponse(response);
        } catch (RestClientException e) {
            log.error("Erreur appel Open-Meteo Archive : {}", e.getMessage());
            throw e;
        }
    }

    private OpenMeteoArchiveResponse parseResponse(JsonNode root) {
        if (root == null || !root.has("daily")) {
            throw new RestClientException("Réponse Open-Meteo invalide");
        }

        JsonNode daily = root.get("daily");
        
        return new OpenMeteoArchiveResponse(
                extractArray(daily, "time"),
                extractArray(daily, "temperature_2m_min"),
                extractArray(daily, "temperature_2m_max"),
                extractArray(daily, "temperature_2m_mean"),
                extractArray(daily, "precipitation_sum"),
                extractArray(daily, "wind_speed_10m_max")
        );
    }

    private String[] extractArray(JsonNode daily, String field) {
        if (!daily.has(field)) {
            return new String[0];
        }
        
        JsonNode array = daily.get(field);
        String[] result = new String[array.size()];
        for (int i = 0; i < array.size(); i++) {
            JsonNode node = array.get(i);
            result[i] = node.isNull() ? null : node.asText();
        }
        return result;
    }
}
