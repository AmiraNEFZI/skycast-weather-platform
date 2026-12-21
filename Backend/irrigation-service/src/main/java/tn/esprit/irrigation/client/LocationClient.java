package tn.esprit.irrigation.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import tn.esprit.irrigation.client.dto.VilleDto;

/**
 * Client Feign pour MS1 (service location).
 * Découvert via Eureka par son nom (ms1.service-name).
 * Aucune URL en dur.
 */
@FeignClient(name = "${ms1.service-name}")
public interface LocationClient {
    
    @GetMapping("/cities/{cityId}")
    VilleDto getById(@PathVariable("cityId") Long cityId);
}
