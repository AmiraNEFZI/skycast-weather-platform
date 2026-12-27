package tn.esprit.notificationalert.Controller;

import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import tn.esprit.notificationalert.Entity.Notification;
import tn.esprit.notificationalert.Service.NotificationService;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/notifications")
@Tag(
        name = "Notifications",
        description = "Consultation et lecture des notifications personnelles"
)
public class NotificationController {

    private final NotificationService service;

    public NotificationController(NotificationService service) {
        this.service = service;
    }

    @GetMapping
    public List<Notification> lister(
            @AuthenticationPrincipal Jwt jwt) {

        return service.lister(jwt.getSubject());
    }

    @GetMapping("/non-lues/count")
    public Map<String, Long> compterNonLues(
            @AuthenticationPrincipal Jwt jwt) {

        return Map.of(
                "nombre", service.compterNonLues(jwt.getSubject()));
    }

    @GetMapping("/{id}")
    public Notification consulter(
            @PathVariable("id") UUID id,
            @AuthenticationPrincipal Jwt jwt) {

        return service.consulter(id, jwt.getSubject());
    }

    @PatchMapping("/{id}/lecture")
    public Notification marquerCommeLue(
            @PathVariable("id") UUID id,
            @AuthenticationPrincipal Jwt jwt) {

        return service.marquerCommeLue(id, jwt.getSubject());
    }
}