package com.skycast.favoritespreferences.client;

import com.skycast.favoritespreferences.dto.CityDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Client OpenFeign vers MS1 (location-service).
 * name = nom du service dans Eureka : aucune URL ni port en dur.
 */
@FeignClient(name = "MS1")
public interface LocationClient {

    // Chemin exact du controleur CityController de MS1
    @GetMapping("/cities/{cityId}")
    CityDto findById(@PathVariable("cityId") Long cityId);
}
