package tn.esprit.notificationalert.Controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@Profile("local")
public class InstanceController {

    private static final Logger log =
            LoggerFactory.getLogger(InstanceController.class);

    @Value("${server.port}")
    private int port;

    @GetMapping("/api/notifications/instance")
    public Map<String, Object> instance() {
        log.info("Requête reçue par l'instance sur le port {}", port);

        return Map.of(
                "service", "notification-alert-service",
                "port", port
        );
    }
}