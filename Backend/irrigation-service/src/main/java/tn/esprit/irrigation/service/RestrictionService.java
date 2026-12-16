package tn.esprit.irrigation.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.irrigation.dto.RestrictionRequest;
import tn.esprit.irrigation.dto.RestrictionResponse;
import tn.esprit.irrigation.entity.RestrictionIrrigation;
import tn.esprit.irrigation.enums.StatutParcelle;
import tn.esprit.irrigation.event.IrrigationEventPublisher;
import tn.esprit.irrigation.repository.ParcelleRepository;
import tn.esprit.irrigation.repository.RestrictionIrrigationRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class RestrictionService {

    private final RestrictionIrrigationRepository restrictionRepository;
    private final ParcelleRepository parcelleRepository;
    private final IrrigationEventPublisher eventPublisher;

    public List<RestrictionResponse> listerAvecFiltre(String villeId, String statut) {
        List<RestrictionIrrigation> restrictions;
        
        if (villeId != null && !villeId.isBlank()) {
            restrictions = restrictionRepository.findByVilleId(villeId);
        } else {
            restrictions = restrictionRepository.findAll();
        }

        // Filtrer par statut si fourni
        if (statut != null && !statut.isBlank()) {
            LocalDate today = LocalDate.now();
            restrictions = restrictions.stream()
                    .filter(r -> calculerStatut(r, today).equals(statut))
                    .collect(Collectors.toList());
        }

        return restrictions.stream().map(this::toResponse).collect(Collectors.toList());
    }

    public List<RestrictionResponse> listerActives(String villeId) {
        if (villeId == null || villeId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "villeId est obligatoire");
        }

        LocalDate today = LocalDate.now();
        List<RestrictionIrrigation> actives = restrictionRepository.findActivesAt(villeId, today);
        return actives.stream().map(this::toResponse).collect(Collectors.toList());
    }

    @Transactional
    public RestrictionResponse creer(RestrictionRequest req, String userId) {
        // Validation : dateFin >= dateDebut
        if (req.dateFin().isBefore(req.dateDebut())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, 
                    "La date de fin doit être postérieure ou égale à la date de début");
        }

        RestrictionIrrigation restriction = new RestrictionIrrigation();
        restriction.setVilleId(req.villeId());
        restriction.setDateDebut(req.dateDebut());
        restriction.setDateFin(req.dateFin());
        restriction.setMotif(req.motif());
        restriction.setCreePar(userId);

        RestrictionIrrigation saved = restrictionRepository.save(restriction);
        log.info("Restriction créée : id={}, villeId={}, {} à {}", 
                saved.getId(), req.villeId(), req.dateDebut(), req.dateFin());

        // Publier événement : récupérer les userIds distincts des parcelles ACTIVE de cette ville
        List<String> userIds = parcelleRepository.findByVilleIdAndStatut(req.villeId(), StatutParcelle.ACTIVE)
                .stream()
                .map(p -> p.getUserId())
                .distinct()
                .collect(Collectors.toList());

        eventPublisher.publierRestriction(
                saved.getId(), req.villeId(), req.dateDebut(), req.dateFin(), req.motif(), userIds
        );

        return toResponse(saved);
    }

    @Transactional
    public RestrictionResponse modifier(Long id, RestrictionRequest req) {
        RestrictionIrrigation restriction = restrictionRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Restriction introuvable"));

        // Validation : dateFin >= dateDebut
        if (req.dateFin().isBefore(req.dateDebut())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, 
                    "La date de fin doit être postérieure ou égale à la date de début");
        }

        restriction.setVilleId(req.villeId());
        restriction.setDateDebut(req.dateDebut());
        restriction.setDateFin(req.dateFin());
        restriction.setMotif(req.motif());

        RestrictionIrrigation saved = restrictionRepository.save(restriction);
        log.info("Restriction {} modifiée", id);
        
        // Pas d'événement pour la modification
        return toResponse(saved);
    }

    @Transactional
    public void supprimer(Long id) {
        RestrictionIrrigation restriction = restrictionRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Restriction introuvable"));

        restrictionRepository.delete(restriction);
        log.info("Restriction {} supprimée", id);
    }

    private RestrictionResponse toResponse(RestrictionIrrigation r) {
        LocalDate today = LocalDate.now();
        String statut = calculerStatut(r, today);
        
        return new RestrictionResponse(
                r.getId(),
                r.getVilleId(),
                r.getDateDebut(),
                r.getDateFin(),
                r.getMotif(),
                r.getCreePar(),
                statut
        );
    }

    private String calculerStatut(RestrictionIrrigation r, LocalDate today) {
        if (r.getDateDebut().isAfter(today)) {
            return "A_VENIR";
        } else if (!r.getDateFin().isBefore(today)) {
            return "ACTIVE";
        } else {
            return "TERMINEE";
        }
    }
}
