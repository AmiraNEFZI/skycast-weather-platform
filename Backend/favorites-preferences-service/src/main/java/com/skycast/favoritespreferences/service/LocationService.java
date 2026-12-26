package com.skycast.favoritespreferences.service;

import com.skycast.favoritespreferences.client.LocationClient;
import com.skycast.favoritespreferences.dto.CityDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Communication synchrone MS4 -> MS1 (OpenFeign + Eureka).
 */
@Service
@RequiredArgsConstructor
public class LocationService {

    private final LocationClient locationClient;

    /**
     * Demande une ville a MS1 et attend sa reponse.
     * Les erreurs Feign sont converties par GlobalExceptionHandler :
     * ville inconnue -> 404, reponse illisible -> 502, MS1 indisponible -> 503.
     */
    public CityDto getCity(Long cityId) {
        return locationClient.findById(cityId);
    }
}
