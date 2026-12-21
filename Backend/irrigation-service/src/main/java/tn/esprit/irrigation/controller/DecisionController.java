package tn.esprit.irrigation.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import tn.esprit.irrigation.dto.DecisionResponse;
import tn.esprit.irrigation.service.DecisionService;
import tn.esprit.irrigation.util.SecurityUtil;

@RestController
@RequestMapping("/api/irrigation/parcelles/{id}")
@RequiredArgsConstructor
public class DecisionController {

    private final DecisionService decisionService;
    private final SecurityUtil securityUtil;

    @GetMapping("/decision")
    public DecisionResponse getDecision(@PathVariable Long id) {
        String userId = securityUtil.getCurrentUserId();
        return decisionService.decider(id, userId);
    }
}
