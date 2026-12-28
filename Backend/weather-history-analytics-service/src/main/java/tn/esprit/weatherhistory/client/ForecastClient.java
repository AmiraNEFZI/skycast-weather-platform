package tn.esprit.weatherhistory.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import tn.esprit.weatherhistory.client.dto.CurrentWeatherDto;

/**
 * Client Feign pour MS3 (forecast-service).
 * Découvert via Eureka par son nom (ms3.service-name).
 * Utilisé pour récupérer la météo actuelle et la comparer avec l'historique.
 */
@FeignClient(name = "${ms3.service-name}")
public interface ForecastClient {

    /**
     * Récupérer la météo actuelle pour une ville.
     * Endpoint public de MS3 (ForecastPublicController).
     *
     * @param villeId Identifiant MS1 en texte (ex: "6")
     * @return Météo actuelle (température, humidité, vent, condition)
     */
    @GetMapping("/api/forecasts/actuelle/{villeId}")
    CurrentWeatherDto getCurrentWeather(@PathVariable("villeId") String villeId);
}
