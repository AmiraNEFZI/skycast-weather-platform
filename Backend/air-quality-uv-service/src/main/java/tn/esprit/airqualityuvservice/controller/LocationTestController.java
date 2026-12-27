package tn.esprit.airqualityuvservice.controller;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.airqualityuvservice.client.LocationClient;
import tn.esprit.airqualityuvservice.client.dto.VilleDto;

@RestController
@RequestMapping("/api/air-quality")
@ConditionalOnProperty(
        name = {
                "skycast.feign-test.enabled",
                "air-quality.test-location.enabled"
        },
        havingValue = "true"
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
