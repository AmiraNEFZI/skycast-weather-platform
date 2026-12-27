package tn.esprit.weatherhistory.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import tn.esprit.weatherhistory.client.dto.CurrentWeatherDto;

/**
 * Client Feign pour MS3 (forecast-service).
 * Découvert via Eureka par son nom (ms3.service-name).
 * Utilisé pour récupérer la météo actuelle et la comparer avec l'historique.
 * 
 * Endpoint réel de MS3 : GET /api/forecasts/actuelle/{villeId}.
 */
@FeignClient(name = "${ms3.service-name}", fallback = ForecastClientFallback.class)
public interface ForecastClient {
    
    /**
     * Récupérer la météo actuelle pour une ville
     * @param villeId Identifiant MS1 en texte (ex: "6")
     * @return Météo actuelle (temp min/max/moy)
     */
    @GetMapping("/api/forecasts/actuelle/{villeId}")
    CurrentWeatherDto getCurrentWeather(@PathVariable("villeId") String villeId);
}
