package tn.esprit.irrigation.client;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class ForecastClient {

    private final String baseUrl;
    private final boolean enabled;
    private final RestClient restClient;

    public ForecastClient(
            @Value("${ms3.base-url}") String baseUrl,
            @Value("${ms3.enabled:false}") boolean enabled) {
        this.baseUrl = baseUrl;
        this.enabled = enabled;
        
        var factory = new org.springframework.http.client.SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(2000);
        factory.setReadTimeout(3000);
        
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(factory)
                .build();
    }

    /**
     * Récupère la probabilité de pluie maximale dans les prochaines 24h pour une ville.
     * Retourne null si MS3 est désactivé ou en cas d'erreur.
     */
    public Integer probaPluie24h(String villeId) {
        if (!enabled) {
            log.debug("MS3 désactivé, probabilité de pluie indisponible");
            return null;
        }

        try {
            // GET /api/forecasts/horaires/{villeId}
            Object response = restClient.get()
                    .uri("/api/forecasts/horaires/{villeId}", villeId)
                    .retrieve()
                    .body(Object.class);

            if (!(response instanceof List<?>)) {
                log.warn("MS3 : réponse non-tableau pour villeId={}", villeId);
                return null;
            }

            @SuppressWarnings("unchecked")
            List<Map<String, Object>> forecasts = (List<Map<String, Object>>) response;

            // Prendre les 24 premiers éléments
            int limit = Math.min(24, forecasts.size());
            double maxProba = 0.0;

            for (int i = 0; i < limit; i++) {
                Map<String, Object> forecast = forecasts.get(i);
                Object probaObj = forecast.get("probabilitePluie");
                
                if (probaObj instanceof Number) {
                    double proba = ((Number) probaObj).doubleValue();
                    maxProba = Math.max(maxProba, proba);
                }
            }

            int result = (int) Math.round(maxProba);
            log.info("MS3 : probabilité pluie 24h pour villeId={} : {}%", villeId, result);
            return result;

        } catch (Exception e) {
            log.warn("MS3 indisponible pour villeId={} : {}", villeId, e.getMessage());
            return null;
        }
    }
}
