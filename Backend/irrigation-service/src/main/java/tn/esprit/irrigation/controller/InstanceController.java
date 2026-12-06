package tn.esprit.irrigation.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
public class InstanceController {
    @Value("${server.port}") 
    private String port;

    @GetMapping("/api/irrigation/instance")
    public Map<String, String> info() {
        return Map.of("service", "irrigation-service", "port", port);
    }
}
