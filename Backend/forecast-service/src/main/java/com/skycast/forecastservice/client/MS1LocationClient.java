package com.skycast.forecastservice.client;

import com.skycast.forecastservice.client.dto.VilleDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Client Feign vers MS1 – Location Service.
 * Utilisé pour vérifier l'existence d'une ville et récupérer ses coordonnées GPS.
 */
@FeignClient(name = "location-service", url = "${ms1.service.url}")
public interface MS1LocationClient {

    /**
     * Vérifie et récupère une ville par son identifiant.
     * Lève une FeignException.NotFound (404) si la ville n'existe pas.
     */
    @GetMapping("/locations/{villeId}")
    VilleDto getVilleById(@PathVariable("villeId") String villeId);
}
