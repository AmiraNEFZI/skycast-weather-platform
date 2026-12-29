package tn.esprit.irrigation.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import tn.esprit.irrigation.client.dto.PrevisionHoraireDto;
import tn.esprit.irrigation.client.dto.PrevisionQuotidienneDto;

import java.util.List;

/**
 * Client Feign pour MS3 (forecast-service).
 * Découvert via Eureka par son nom (ms3.service-name).
 * Aucune URL en dur.
 */
@FeignClient(name = "${ms3.service-name}")
public interface ForecastFeignClient {
    
    @GetMapping("/api/forecasts/horaires/{villeId}")
    List<PrevisionHoraireDto> horaires(@PathVariable("villeId") String villeId);

    @GetMapping("/api/forecasts/quotidiennes/{villeId}")
    List<PrevisionQuotidienneDto> quotidiennes(@PathVariable("villeId") String villeId);
}
