package tn.esprit.airqualityuvservice.controller;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;
import tn.esprit.airqualityuvservice.client.LocationClient;
import tn.esprit.airqualityuvservice.client.dto.VilleDto;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

@RestController
@RequestMapping("/api/air-quality")
@ConditionalOnProperty(
        name = "skycast.feign-test.enabled",
        havingValue = "true"
)
@ConditionalOnProperty(
        name = "air-quality.test-location.enabled",
        havingValue = "true",
        matchIfMissing = false
)
public class LocationTestController {

    private final LocationClient locationClient;

    public LocationTestController(LocationClient locationClient) {
        this.locationClient = locationClient;
    }

    @GetMapping("/test-location/{villeId}")
    public VilleDto getVille(@PathVariable Long villeId) {
        return locationClient.findById(villeId);
    }
}
