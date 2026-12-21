package tn.esprit.irrigation.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.irrigation.dto.IrrigationRequest;
import tn.esprit.irrigation.dto.IrrigationResponse;
import tn.esprit.irrigation.entity.Irrigation;
import tn.esprit.irrigation.entity.Parcelle;
import tn.esprit.irrigation.enums.ModeIrrigation;
import tn.esprit.irrigation.enums.StatutParcelle;
import tn.esprit.irrigation.repository.IrrigationRepository;
import tn.esprit.irrigation.repository.ParcelleRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class IrrigationService {

    private static final String PARCELLE_INTROUVABLE = "Parcelle introuvable";

    private final IrrigationRepository irrigationRepository;
    private final ParcelleRepository parcelleRepository;
    private final BilanHydriqueService bilanHydriqueService;

    @Transactional
    public IrrigationResponse creer(Long parcelleId, String userId, IrrigationRequest req) {
        Parcelle parcelle = parcelleRepository.findByIdAndUserId(parcelleId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, PARCELLE_INTROUVABLE));

        validerIrrigation(parcelle, req);

        double volumeM3 = calculerVolume(req.dureeH(), parcelle.getDebitPompeM3h());
        double quantiteMm = calculerQuantite(volumeM3, parcelle.getSurfaceHa(), parcelle.getModeIrrigation());

        Irrigation irrigation = new Irrigation();
        irrigation.setParcelle(parcelle);
        irrigation.setDateIrrigation(req.dateIrrigation());
        irrigation.setDureeH(req.dureeH());
        irrigation.setVolumeM3(volumeM3);
        irrigation.setQuantiteMm(quantiteMm);

        Irrigation saved = irrigationRepository.save(irrigation);
        log.info("Irrigation créée : parcelle {}, date {}, durée {} h, volume {} m³, quantité {} mm",
                parcelleId, req.dateIrrigation(), req.dureeH(), volumeM3, quantiteMm);

        // Recalculer les bilans depuis la date de l'irrigation si elle est <= dernier bilan
        bilanHydriqueService.recalculerDepuis(parcelle, req.dateIrrigation());

        return toResponse(saved);
    }

    @Transactional
    public IrrigationResponse modifier(Long parcelleId, Long irrigationId, String userId, IrrigationRequest req) {
        Parcelle parcelle = parcelleRepository.findByIdAndUserId(parcelleId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, PARCELLE_INTROUVABLE));

        Irrigation irrigation = irrigationRepository.findByIdAndParcelleId(irrigationId, parcelleId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Irrigation introuvable"));

        validerIrrigation(parcelle, req);

        // Mémoriser l'ancienne date pour recalculer depuis la plus petite des deux
        LocalDate ancienneDate = irrigation.getDateIrrigation();
        LocalDate dateDebut = ancienneDate.isBefore(req.dateIrrigation()) ? ancienneDate : req.dateIrrigation();

        double volumeM3 = calculerVolume(req.dureeH(), parcelle.getDebitPompeM3h());
        double quantiteMm = calculerQuantite(volumeM3, parcelle.getSurfaceHa(), parcelle.getModeIrrigation());

        irrigation.setDateIrrigation(req.dateIrrigation());
        irrigation.setDureeH(req.dureeH());
        irrigation.setVolumeM3(volumeM3);
        irrigation.setQuantiteMm(quantiteMm);

        Irrigation saved = irrigationRepository.save(irrigation);
        log.info("Irrigation {} modifiée : parcelle {}, date {}, durée {} h, volume {} m³, quantité {} mm",
                irrigationId, parcelleId, req.dateIrrigation(), req.dureeH(), volumeM3, quantiteMm);

        // Recalculer les bilans depuis la plus petite des deux dates
        bilanHydriqueService.recalculerDepuis(parcelle, dateDebut);

        return toResponse(saved);
    }

    public List<IrrigationResponse> lister(Long parcelleId, String userId) {
        Parcelle parcelle = parcelleRepository.findByIdAndUserId(parcelleId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, PARCELLE_INTROUVABLE));

        List<Irrigation> irrigations = irrigationRepository.findByParcelleIdOrderByDateIrrigationDesc(parcelleId);
        return irrigations.stream().map(this::toResponse).collect(Collectors.toList());
    }

    @Transactional
    public void supprimer(Long parcelleId, Long irrigationId, String userId) {
        Parcelle parcelle = parcelleRepository.findByIdAndUserId(parcelleId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, PARCELLE_INTROUVABLE));

        Irrigation irrigation = irrigationRepository.findByIdAndParcelleId(irrigationId, parcelleId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Irrigation introuvable"));

        LocalDate dateIrrigation = irrigation.getDateIrrigation();
        irrigationRepository.delete(irrigation);
        log.info("Irrigation {} supprimée pour parcelle {}", irrigationId, parcelleId);

        // Recalculer les bilans depuis la date de l'irrigation supprimée
        bilanHydriqueService.recalculerDepuis(parcelle, dateIrrigation);
    }

    private IrrigationResponse toResponse(Irrigation i) {
        return new IrrigationResponse(
                i.getId(),
                i.getParcelle().getId(),
                i.getDateIrrigation(),
                i.getDureeH(),
                i.getVolumeM3(),
                i.getQuantiteMm()
        );
    }

    /**
     * Valide qu'une irrigation peut être créée/modifiée pour cette parcelle à cette date.
     */
    private void validerIrrigation(Parcelle parcelle, IrrigationRequest req) {
        // Vérification : parcelle ACTIVE
        if (parcelle.getStatut() != StatutParcelle.ACTIVE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, 
                    "La parcelle doit être active pour déclarer une irrigation");
        }

        // Vérification : dateIrrigation entre dateSemis et aujourd'hui
        LocalDate today = LocalDate.now();
        if (req.dateIrrigation().isBefore(parcelle.getDateSemis())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La date d'irrigation ne peut pas être antérieure à la date de semis");
        }
        if (req.dateIrrigation().isAfter(today)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La date d'irrigation ne peut pas être dans le futur");
        }
    }

    /**
     * Calcule le volume d'eau en m³ (arrondi à 1 décimale).
     */
    private double calculerVolume(double dureeH, double debitPompeM3h) {
        return BilanCalculator.r1(dureeH * debitPompeM3h);
    }

    /**
     * Calcule la quantité d'eau en mm (arrondi à 2 décimales).
     */
    private double calculerQuantite(double volumeM3, double surfaceHa, ModeIrrigation modeIrrigation) {
        return BilanCalculator.quantiteMm(volumeM3, surfaceHa, modeIrrigation);
    }
}
