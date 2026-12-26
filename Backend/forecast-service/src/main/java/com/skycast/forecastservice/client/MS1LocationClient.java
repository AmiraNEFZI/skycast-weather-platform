package com.skycast.forecastservice.client;

import com.skycast.forecastservice.client.dto.VilleDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Client Feign vers MS1 – Location Service.
 * Utilisé pour vérifier l'existence d'une ville et récupérer ses coordonnées GPS.
 * Conformément au contrat: GET /cities/{cityId} où cityId = id numérique MS1
 */
@FeignClient(name = "ms1")
public interface MS1LocationClient {

    /**
     * Vérifie et récupère une ville par son ID numérique MS1.
     * Lève une FeignException.NotFound (404) si la ville n'existe pas.
     * Exemple: GET /cities/1 pour Tunis
     */
    @GetMapping("/cities/{cityId}")
    VilleDto getVilleById(@PathVariable("cityId") Long cityId);
}
