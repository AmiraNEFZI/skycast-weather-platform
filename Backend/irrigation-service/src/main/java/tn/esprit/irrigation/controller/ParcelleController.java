package tn.esprit.irrigation.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import tn.esprit.irrigation.dto.ParcelleRequest;
import tn.esprit.irrigation.entity.Parcelle;
import tn.esprit.irrigation.service.ParcelleService;

import java.util.List;

@RestController
@RequestMapping("/api/irrigation/parcelles")
@RequiredArgsConstructor
public class ParcelleController {

    private final ParcelleService parcelleService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Parcelle creer(
            @RequestHeader("X-User-Id") String userId,
            @Valid @RequestBody ParcelleRequest request
    ) {
        return parcelleService.creer(userId, request);
    }

    @GetMapping
    public List<Parcelle> lister(@RequestHeader("X-User-Id") String userId) {
        return parcelleService.listerParUtilisateur(userId);
    }
}
