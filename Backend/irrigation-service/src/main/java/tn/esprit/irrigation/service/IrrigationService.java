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

    private final IrrigationRepository irrigationRepository;
    private final ParcelleRepository parcelleRepository;

    @Transactional
    public IrrigationResponse creer(Long parcelleId, String userId, IrrigationRequest req) {
        Parcelle parcelle = parcelleRepository.findByIdAndUserId(parcelleId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Parcelle introuvable"));

        // Vérification : parcelle ACTIVE
        if (parcelle.getStatut() != StatutParcelle.ACTIVE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La parcelle doit être active pour déclarer une irrigation");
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

        // Calculs : volumeM3 et quantiteMm
        double volumeM3 = BilanCalculator.r1(req.dureeH() * parcelle.getDebitPompeM3h());
        double quantiteMm = BilanCalculator.quantiteMm(volumeM3, parcelle.getSurfaceHa(), parcelle.getModeIrrigation());

        Irrigation irrigation = new Irrigation();
        irrigation.setParcelle(parcelle);
        irrigation.setDateIrrigation(req.dateIrrigation());
        irrigation.setDureeH(req.dureeH());
        irrigation.setVolumeM3(volumeM3);
        irrigation.setQuantiteMm(quantiteMm);

        Irrigation saved = irrigationRepository.save(irrigation);
        log.info("Irrigation créée : parcelle {}, date {}, durée {} h, volume {} m³, quantité {} mm",
                parcelleId, req.dateIrrigation(), req.dureeH(), volumeM3, quantiteMm);

        return toResponse(saved);
    }

    public List<IrrigationResponse> lister(Long parcelleId, String userId) {
        Parcelle parcelle = parcelleRepository.findByIdAndUserId(parcelleId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Parcelle introuvable"));

        List<Irrigation> irrigations = irrigationRepository.findByParcelleIdOrderByDateIrrigationDesc(parcelleId);
        return irrigations.stream().map(this::toResponse).collect(Collectors.toList());
    }

    @Transactional
    public void supprimer(Long parcelleId, Long irrigationId, String userId) {
        Parcelle parcelle = parcelleRepository.findByIdAndUserId(parcelleId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Parcelle introuvable"));

        Irrigation irrigation = irrigationRepository.findByIdAndParcelleId(irrigationId, parcelleId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Irrigation introuvable"));

        irrigationRepository.delete(irrigation);
        log.info("Irrigation {} supprimée pour parcelle {}", irrigationId, parcelleId);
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
}
