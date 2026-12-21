package tn.esprit.irrigation.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.irrigation.dto.BilanResponse;
import tn.esprit.irrigation.dto.PageResponse;
import tn.esprit.irrigation.dto.RapportResponse;
import tn.esprit.irrigation.entity.BilanHydrique;
import tn.esprit.irrigation.entity.Culture;
import tn.esprit.irrigation.entity.Parcelle;
import tn.esprit.irrigation.enums.Stade;
import tn.esprit.irrigation.repository.BilanHydriqueRepository;
import tn.esprit.irrigation.repository.IrrigationRepository;
import tn.esprit.irrigation.repository.ParcelleRepository;
import tn.esprit.irrigation.service.BilanCalculator;
import tn.esprit.irrigation.service.BilanHydriqueService;
import tn.esprit.irrigation.util.SecurityUtil;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/irrigation/parcelles/{id}")
@RequiredArgsConstructor
public class BilanController {

    private final BilanHydriqueService bilanHydriqueService;
    private final BilanHydriqueRepository bilanHydriqueRepository;
    private final IrrigationRepository irrigationRepository;
    private final ParcelleRepository parcelleRepository;
    private final SecurityUtil securityUtil;

    @PostMapping("/bilans/calculer")
    public List<BilanResponse> calculerBilans(@PathVariable Long id) {
        String userId = securityUtil.getCurrentUserId();
        
        Parcelle parcelle = parcelleRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Parcelle introuvable"));

        List<BilanHydrique> bilans = bilanHydriqueService.calculerPourParcelle(parcelle);
        return bilans.stream().map(this::toBilanResponse).collect(Collectors.toList());
    }

    @GetMapping("/bilans")
    public PageResponse<BilanResponse> listerBilans(
            @PathVariable Long id,
            @RequestParam(required = false) LocalDate from,
            @RequestParam(required = false) LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "30") int size) {
        
        String userId = securityUtil.getCurrentUserId();
        
        Parcelle parcelle = parcelleRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Parcelle introuvable"));

        // Par défaut : 30 derniers jours
        if (from == null && to == null) {
            to = LocalDate.now().minusDays(1);
            from = to.minusDays(29);
        } else if (from == null) {
            from = to.minusDays(29);
        } else if (to == null) {
            to = LocalDate.now().minusDays(1);
        }

        Pageable pageable = PageRequest.of(page, size);
        Page<BilanHydrique> bilansPage = bilanHydriqueRepository.findByParcelleIdAndDateBilanBetweenOrderByDateBilanDesc(
                id, from, to, pageable);

        Page<BilanResponse> responsePage = bilansPage.map(this::toBilanResponse);
        return PageResponse.of(responsePage);
    }

    @GetMapping("/bilans/dernier")
    public BilanResponse dernierBilan(@PathVariable Long id) {
        String userId = securityUtil.getCurrentUserId();
        
        Parcelle parcelle = parcelleRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Parcelle introuvable"));

        BilanHydrique dernierBilan = bilanHydriqueRepository.findLastBilanByParcelleId(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Aucun bilan calculé"));

        return toBilanResponse(dernierBilan);
    }

    @GetMapping("/rapport")
    public RapportResponse rapport(@PathVariable Long id) {
        String userId = securityUtil.getCurrentUserId();
        
        Parcelle parcelle = parcelleRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Parcelle introuvable"));

        Culture culture = parcelle.getCulture();
        LocalDate dateSemis = parcelle.getDateSemis();
        LocalDate today = LocalDate.now();
        long jourCycle = ChronoUnit.DAYS.between(dateSemis, today);
        if (jourCycle < 0) jourCycle = 0;
        
        int dureeCycle = BilanCalculator.dureeCycle(culture);
        
        // Stade actuel
        Stade stadeActuel = jourCycle < 0 ? Stade.INITIAL : BilanCalculator.stade(culture, jourCycle);

        // Récupérer tous les bilans depuis le semis
        List<BilanHydrique> bilans = bilanHydriqueRepository.findByParcelleIdAndDateBilanGreaterThanEqual(id, dateSemis);

        int nbJoursBilan = bilans.size();
        double totalEtcMm = bilans.stream().mapToDouble(b -> b.getEtcMm() != null ? b.getEtcMm() : 0.0).sum();
        double totalPluieMm = bilans.stream().mapToDouble(b -> b.getPluieMm() != null ? b.getPluieMm() : 0.0).sum();
        double totalIrrigationMm = bilans.stream().mapToDouble(b -> b.getIrrigationMm() != null ? b.getIrrigationMm() : 0.0).sum();
        double totalDrainageMm = bilans.stream().mapToDouble(b -> b.getDrainageMm() != null ? b.getDrainageMm() : 0.0).sum();

        // Total volume irrigué (m³)
        Double totalVolumeM3 = irrigationRepository.sumVolumeM3ByParcelleIdSinceDate(id, dateSemis);
        double totalVolumeM3Irrigue = totalVolumeM3 != null ? totalVolumeM3 : 0.0;

        // Jours sous seuil
        double ru = parcelle.getReserveUtileMm() != null ? parcelle.getReserveUtileMm() 
                : BilanCalculator.reserveUtileMm(parcelle.getTypeSol(), culture);
        double seuilMm = BilanCalculator.seuilMm(culture, ru);
        
        int joursSousSeuil = (int) bilans.stream()
                .filter(b -> b.getReserveMm() != null && b.getReserveMm() < seuilMm)
                .count();

        // Taux moyen
        double tauxMoyen = nbJoursBilan > 0 
                ? bilans.stream().mapToInt(b -> b.getTauxRemplissage() != null ? b.getTauxRemplissage() : 0).average().orElse(0.0)
                : 0.0;

        return new RapportResponse(
                id,
                parcelle.getNom(),
                culture.getNom(),
                dateSemis,
                jourCycle,
                dureeCycle,
                stadeActuel,
                nbJoursBilan,
                BilanCalculator.r2(totalEtcMm),
                BilanCalculator.r2(totalPluieMm),
                BilanCalculator.r2(totalIrrigationMm),
                BilanCalculator.r2(totalDrainageMm),
                totalVolumeM3Irrigue,
                joursSousSeuil,
                BilanCalculator.r2(tauxMoyen)
        );
    }

    private BilanResponse toBilanResponse(BilanHydrique b) {
        return new BilanResponse(
                b.getId(),
                b.getParcelle().getId(),
                b.getDateBilan(),
                b.getStade(),
                b.getEt0Mm(),
                b.getKc(),
                b.getEtcMm(),
                b.getPluieMm(),
                b.getIrrigationMm(),
                b.getDrainageMm(),
                b.getReserveMm(),
                b.getTauxRemplissage(),
                b.getAutonomieJours()
        );
    }
}
