package tn.esprit.irrigation.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import tn.esprit.irrigation.dto.IrrigationRequest;
import tn.esprit.irrigation.dto.IrrigationResponse;
import tn.esprit.irrigation.service.IrrigationService;
import tn.esprit.irrigation.util.SecurityUtil;

import java.util.List;

@RestController
@RequestMapping("/api/irrigation/parcelles/{id}/irrigations")
@RequiredArgsConstructor
public class IrrigationController {

    private final IrrigationService irrigationService;
    private final SecurityUtil securityUtil;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public IrrigationResponse creer(
            @PathVariable Long id,
            @Valid @RequestBody IrrigationRequest request) {
        String userId = securityUtil.getCurrentUserId();
        return irrigationService.creer(id, userId, request);
    }

    @GetMapping
    public List<IrrigationResponse> lister(@PathVariable Long id) {
        String userId = securityUtil.getCurrentUserId();
        return irrigationService.lister(id, userId);
    }

    @DeleteMapping("/{irrigationId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimer(@PathVariable Long id, @PathVariable Long irrigationId) {
        String userId = securityUtil.getCurrentUserId();
        irrigationService.supprimer(id, irrigationId, userId);
    }

    @PutMapping("/{irrigationId}")
    public IrrigationResponse modifier(
            @PathVariable Long id,
            @PathVariable Long irrigationId,
            @Valid @RequestBody IrrigationRequest request) {
        String userId = securityUtil.getCurrentUserId();
        return irrigationService.modifier(id, irrigationId, userId, request);
    }
}
