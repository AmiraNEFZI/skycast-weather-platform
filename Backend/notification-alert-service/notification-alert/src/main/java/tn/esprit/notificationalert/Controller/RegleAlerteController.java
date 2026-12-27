package tn.esprit.notificationalert.Controller;

import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.esprit.notificationalert.Entity.RegleAlerte;
import tn.esprit.notificationalert.Service.RegleAlerteService;

import java.net.URI;
import java.util.List;
import java.util.UUID;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;

@RestController
@RequestMapping("/api/alertes/regles")
@Profile("local")

@Tag(name = "Règles d’alerte", description = "Création, consultation et gestion des règles d’alerte")
public class RegleAlerteController {


    private final RegleAlerteService service;

    public RegleAlerteController(RegleAlerteService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<RegleAlerte> creer(
            @RequestBody RegleAlerte regle,
            @AuthenticationPrincipal Jwt jwt) {

        RegleAlerte resultat = service.creer(
                regle, jwt.getSubject());

        return ResponseEntity
                .created(URI.create(
                        "/api/alertes/regles/" + resultat.getId()))
                .body(resultat);
    }

    @GetMapping
    public List<RegleAlerte> lister(
            @AuthenticationPrincipal Jwt jwt) {

        return service.lister(jwt.getSubject());
    }

    @GetMapping("/{id}")
    public RegleAlerte consulter(
            @PathVariable("id") UUID id,
            @AuthenticationPrincipal Jwt jwt) {

        return service.consulter(id, jwt.getSubject());
    }

    @PutMapping("/{id}")
    public RegleAlerte modifier(
            @PathVariable("id") UUID id,
            @RequestBody RegleAlerte modification,
            @AuthenticationPrincipal Jwt jwt) {

        return service.modifier(
                id, modification, jwt.getSubject());
    }

    @PatchMapping("/{id}/activation")
    public RegleAlerte changerActivation(
            @PathVariable("id") UUID id,
            @RequestParam("active") boolean active,
            @AuthenticationPrincipal Jwt jwt) {

        return service.changerActivation(
                id, active, jwt.getSubject());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> supprimer(
            @PathVariable("id") UUID id,
            @AuthenticationPrincipal Jwt jwt) {

        service.supprimer(id, jwt.getSubject());
        return ResponseEntity.noContent().build();
    }
}