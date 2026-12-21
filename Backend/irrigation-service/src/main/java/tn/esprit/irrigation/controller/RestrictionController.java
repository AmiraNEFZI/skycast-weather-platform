package tn.esprit.irrigation.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import tn.esprit.irrigation.dto.RestrictionRequest;
import tn.esprit.irrigation.dto.RestrictionResponse;
import tn.esprit.irrigation.service.RestrictionService;
import tn.esprit.irrigation.util.SecurityUtil;

import java.util.List;

@RestController
@RequestMapping("/api/irrigation/restrictions")
@RequiredArgsConstructor
public class RestrictionController {

    private final RestrictionService restrictionService;
    private final SecurityUtil securityUtil;

    @GetMapping
    public List<RestrictionResponse> lister(
            @RequestParam(required = false) String villeId,
            @RequestParam(required = false) String statut) {
        securityUtil.requireAdmin();
        return restrictionService.listerAvecFiltre(villeId, statut);
    }

    @GetMapping("/actives")
    public List<RestrictionResponse> listerActives(@RequestParam String villeId) {
        // Tout utilisateur authentifié peut consulter les restrictions actives
        securityUtil.getCurrentUserId(); // Vérifie juste qu'il y a un utilisateur
        return restrictionService.listerActives(villeId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RestrictionResponse creer(@Valid @RequestBody RestrictionRequest request) {
        securityUtil.requireAdmin();
        String userId = securityUtil.getCurrentUserId();
        return restrictionService.creer(request, userId);
    }

    @PutMapping("/{id}")
    public RestrictionResponse modifier(@PathVariable Long id, @Valid @RequestBody RestrictionRequest request) {
        securityUtil.requireAdmin();
        return restrictionService.modifier(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimer(@PathVariable Long id) {
        securityUtil.requireAdmin();
        restrictionService.supprimer(id);
    }
}
