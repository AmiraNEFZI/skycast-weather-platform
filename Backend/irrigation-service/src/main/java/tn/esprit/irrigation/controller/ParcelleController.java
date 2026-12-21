package tn.esprit.irrigation.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import tn.esprit.irrigation.dto.ParcelleRequest;
import tn.esprit.irrigation.dto.ParcelleResponse;
import tn.esprit.irrigation.enums.StatutParcelle;
import tn.esprit.irrigation.service.ParcelleService;
import tn.esprit.irrigation.util.SecurityUtil;

import java.util.List;

@RestController
@RequestMapping("/api/irrigation/parcelles")
@RequiredArgsConstructor
public class ParcelleController {

    private final ParcelleService parcelleService;
    private final SecurityUtil securityUtil;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ParcelleResponse creer(@Valid @RequestBody ParcelleRequest request) {
        String userId = securityUtil.getCurrentUserId();
        return parcelleService.creer(userId, request);
    }

    @GetMapping
    public List<ParcelleResponse> lister(@RequestParam(required = false) StatutParcelle statut) {
        String userId = securityUtil.getCurrentUserId();
        return parcelleService.listerParUtilisateur(userId, statut);
    }

    @GetMapping("/{id}")
    public ParcelleResponse getById(@PathVariable Long id) {
        String userId = securityUtil.getCurrentUserId();
        return parcelleService.getParcelleById(id, userId);
    }

    @PutMapping("/{id}")
    public ParcelleResponse modifier(@PathVariable Long id, @Valid @RequestBody ParcelleRequest request) {
        String userId = securityUtil.getCurrentUserId();
        return parcelleService.modifier(id, userId, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimer(@PathVariable Long id) {
        String userId = securityUtil.getCurrentUserId();
        parcelleService.supprimer(id, userId);
    }
}
