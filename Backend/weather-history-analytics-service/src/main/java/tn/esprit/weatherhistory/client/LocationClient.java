package tn.esprit.weatherhistory.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import tn.esprit.weatherhistory.client.dto.CityDto;

/**
 * Client Feign pour MS1 (location-service).
 * Découvert via Eureka par son nom (ms1.service-name).
 * Utilisé pour valider l'existence d'une ville et récupérer ses coordonnées (lat/lon)
 * pour l'import depuis Open-Meteo Archive.
 */
@FeignClient(name = "${ms1.service-name}")
public interface LocationClient {
    
    /**
     * Récupérer une ville par son ID
     * @param cityId Identifiant MS1 (numérique, ex: 6 pour Sfax)
     * @return Ville avec nom, lat, lon
     * @throws feign.FeignException.NotFound si ville inexistante
     */
    @GetMapping("/cities/{cityId}")
    CityDto getById(@PathVariable("cityId") Long cityId);
}
