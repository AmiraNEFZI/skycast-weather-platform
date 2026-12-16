package tn.esprit.irrigation.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import tn.esprit.irrigation.dto.StatsResponse;
import tn.esprit.irrigation.enums.StatutParcelle;
import tn.esprit.irrigation.repository.BilanHydriqueRepository;
import tn.esprit.irrigation.repository.ParcelleRepository;
import tn.esprit.irrigation.service.BilanCalculator;
import tn.esprit.irrigation.service.BilanHydriqueService;
import tn.esprit.irrigation.util.SecurityUtil;

import java.util.Map;

@RestController
@RequestMapping("/api/irrigation/admin")
@RequiredArgsConstructor
public class AdminController {

    private final ParcelleRepository parcelleRepository;
    private final BilanHydriqueRepository bilanHydriqueRepository;
    private final BilanHydriqueService bilanHydriqueService;
    private final SecurityUtil securityUtil;

    @GetMapping("/stats")
    public StatsResponse getStats() {
        securityUtil.requireAdmin();

        long parcellesActives = parcelleRepository.countByStatut(StatutParcelle.ACTIVE);
        long villesConcernees = parcelleRepository.countDistinctVillesByStatut(StatutParcelle.ACTIVE);

        // Compter les parcelles sous seuil
        long parcellesSousSeuil = parcelleRepository.findByStatut(StatutParcelle.ACTIVE)
                .stream()
                .filter(p -> {
                    var dernierBilan = bilanHydriqueRepository.findLastBilanByParcelleId(p.getId());
                    if (dernierBilan.isEmpty()) return false;
                    
                    double ru = p.getReserveUtileMm() != null ? p.getReserveUtileMm()
                            : BilanCalculator.reserveUtileMm(p.getTypeSol(), p.getCulture());
                    double seuil = BilanCalculator.seuilMm(p.getCulture(), ru);
                    
                    return dernierBilan.get().getReserveMm() < seuil;
                })
                .count();

        return new StatsResponse(parcellesActives, villesConcernees, parcellesSousSeuil);
    }

    @PostMapping("/bilans/calculer")
    public Map<String, Integer> calculerTousBilans() {
        securityUtil.requireAdmin();
        
        int bilansCrees = bilanHydriqueService.calculerPourToutesParcelles();
        return Map.of("bilansCrees", bilansCrees);
    }
}
