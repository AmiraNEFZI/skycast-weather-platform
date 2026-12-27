package tn.esprit.weatherhistory.client;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tn.esprit.weatherhistory.client.dto.CurrentWeatherDto;

/**
 * Fallback pour ForecastClient (résilience)
 * Si MS3 est indisponible, on retourne null au lieu de propager l'erreur
 */
@Component
@Slf4j
public class ForecastClientFallback implements ForecastClient {

    @Override
    public CurrentWeatherDto getCurrentWeather(String villeId) {
        log.warn("MS3 (forecast-service) indisponible pour ville {}, fallback activé", villeId);
        return null;
    }
}
