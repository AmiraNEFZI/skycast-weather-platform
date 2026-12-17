package tn.esprit.irrigation.controller;

import org.springframework.web.bind.annotation.*;
import tn.esprit.irrigation.client.MeteoJour;
import tn.esprit.irrigation.client.OpenMeteoClient;
import java.util.List;

@RestController
@RequestMapping("/api/irrigation/admin")
public class MeteoTestController {
    private final OpenMeteoClient client;
    
    public MeteoTestController(OpenMeteoClient client) { 
        this.client = client; 
    }

    @GetMapping("/meteo-test")
    public List<MeteoJour> test(@RequestParam double latitude, 
                                @RequestParam double longitude,
                                @RequestParam(defaultValue = "3") int jours) {
        return client.recuperer(latitude, longitude, jours);
    }
}
