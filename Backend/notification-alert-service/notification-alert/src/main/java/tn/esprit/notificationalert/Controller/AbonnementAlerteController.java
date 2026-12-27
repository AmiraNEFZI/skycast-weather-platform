package tn.esprit.notificationalert.Controller;

import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import tn.esprit.notificationalert.Entity.CanalNotification;
import tn.esprit.notificationalert.Service.AbonnementAlerteService;
import tn.esprit.notificationalert.dto.AbonnementAlerteDto;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/alertes")
@Tag(name = "Abonnements aux alertes")
public class AbonnementAlerteController {

    private final AbonnementAlerteService service;

    public AbonnementAlerteController(AbonnementAlerteService service) {
        this.service = service;
    }

    @GetMapping("/abonnements")
    public List<AbonnementAlerteDto> lister(
            @AuthenticationPrincipal Jwt jwt) {
        return service.lister(jwt.getSubject());
    }

    @PostMapping("/regles/{regleId}/abonnements")
    public ResponseEntity<AbonnementAlerteDto> creer(
            @PathVariable UUID regleId,
            @RequestParam CanalNotification canal,
            @AuthenticationPrincipal Jwt jwt) {

        AbonnementAlerteDto resultat = service.changerEtat(
                regleId, canal, true, jwt.getSubject(),
                jwt.getClaimAsString("email"));
        return ResponseEntity
                .created(URI.create("/api/alertes/abonnements/" + resultat.id()))
                .body(resultat);
    }

    @PutMapping("/regles/{regleId}/abonnements/{canal}")
    public AbonnementAlerteDto changerEtat(
            @PathVariable UUID regleId,
            @PathVariable CanalNotification canal,
            @RequestParam boolean active,
            @AuthenticationPrincipal Jwt jwt) {
        return service.changerEtat(
                regleId, canal, active, jwt.getSubject(),
                jwt.getClaimAsString("email"));
    }

    @DeleteMapping("/abonnements/{id}")
    public ResponseEntity<Void> supprimer(
            @PathVariable UUID id,
            @AuthenticationPrincipal Jwt jwt) {
        service.supprimer(id, jwt.getSubject());
        return ResponseEntity.noContent().build();
    }
}
