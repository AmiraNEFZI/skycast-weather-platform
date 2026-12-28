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
    private final VilleService villeService;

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
        log.info("Tentative création restriction : villeId={}, dateDebut={}, dateFin={}", 
                req.villeId(), req.dateDebut(), req.dateFin());
        
        // Validation : dateFin >= dateDebut
        if (req.dateFin().isBefore(req.dateDebut())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, 
                    "La date de fin doit être postérieure ou égale à la date de début");
        }

        if (req.dateDebut().isBefore(LocalDate.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La date de début ne peut pas être dans le passé");
        }

        // Résoudre la ville via MS1 (ou utiliser nom fourni si MS1 désactivé)
        VilleInfo villeInfo = villeService.resoudre(req.villeId(), req.villeNom());

        // Utiliser un verrou pessimiste pour éviter les doublons en cas de requêtes simultanées
        synchronized (this) {
            // Vérifier qu'il n'existe pas déjà une restriction identique (même ville, mêmes dates)
            // Passer la valeur ORIGINALE (la requête JPQL fait le LOWER/TRIM)
            boolean doublonExiste = restrictionRepository.existsByVilleIdIgnoreCaseAndDateDebutAndDateFin(
                    req.villeId(), req.dateDebut(), req.dateFin()
            );
            
            log.info("Vérification doublon pour villeId='{}', dateDebut={}, dateFin={} : doublonExiste={}", 
                    req.villeId(), req.dateDebut(), req.dateFin(), doublonExiste);
            
            if (doublonExiste) {
                log.warn("Restriction doublon détectée : villeId={}, dates={} à {}", 
                        req.villeId(), req.dateDebut(), req.dateFin());
                throw new ResponseStatusException(HttpStatus.CONFLICT, 
                        "Une restriction identique existe déjà pour cette ville et cette période");
            }

            RestrictionIrrigation restriction = new RestrictionIrrigation();
            restriction.setVilleId(villeInfo.villeId());
            restriction.setVilleNom(villeInfo.nom());
            restriction.setDateDebut(req.dateDebut());
            restriction.setDateFin(req.dateFin());
            restriction.setMotif(req.motif());
            restriction.setCreePar(userId);

            RestrictionIrrigation saved = restrictionRepository.save(restriction);
            log.info("Restriction créée avec succès : id={}, villeId={}, villeNom={}, {} à {}", 
                    saved.getId(), villeInfo.villeId(), villeInfo.nom(), req.dateDebut(), req.dateFin());

            // Publier événement : récupérer les userIds distincts des parcelles ACTIVE de cette ville
            List<String> userIds = parcelleRepository.findByVilleIdAndStatut(req.villeId(), StatutParcelle.ACTIVE)
                    .stream()
                    .map(p -> p.getUserId())
                    .distinct()
                    .collect(Collectors.toList());

            eventPublisher.publierRestriction(
                    saved.getId(), villeInfo.villeId(), villeInfo.nom(), req.dateDebut(), req.dateFin(), req.motif(), userIds
            );

            return toResponse(saved);
        }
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

        if (!req.dateDebut().equals(restriction.getDateDebut())
                && req.dateDebut().isBefore(LocalDate.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La date de début ne peut pas être dans le passé");
        }

        // Résoudre la ville via MS1 (ou utiliser nom fourni si MS1 désactivé)
        VilleInfo villeInfo = villeService.resoudre(req.villeId(), req.villeNom());

        // Vérifier qu'il n'existe pas déjà une autre restriction identique (exclure celle-ci)
        // Passer la valeur ORIGINALE (la requête JPQL fait le LOWER/TRIM)
        boolean doublonExiste = restrictionRepository.existsByVilleIdIgnoreCaseAndDateDebutAndDateFinAndIdNot(
                req.villeId(), req.dateDebut(), req.dateFin(), id
        );
        
        if (doublonExiste) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, 
                    "Une restriction identique existe déjà pour cette ville et cette période");
        }

        restriction.setVilleId(villeInfo.villeId());
        restriction.setVilleNom(villeInfo.nom());
        restriction.setDateDebut(req.dateDebut());
        restriction.setDateFin(req.dateFin());
        restriction.setMotif(req.motif());

        RestrictionIrrigation saved = restrictionRepository.save(restriction);
        log.info("Restriction {} modifiée : villeNom={}", id, villeInfo.nom());

        // MS1 met à jour sa projection locale (événement distinct de la création pour MS5)
        eventPublisher.publierRestrictionMiseAJour(
                saved.getId(), villeInfo.villeId(), villeInfo.nom(),
                req.dateDebut(), req.dateFin(), req.motif()
        );
        return toResponse(saved);
    }

    @Transactional
    public void supprimer(Long id) {
        RestrictionIrrigation restriction = restrictionRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Restriction introuvable"));

        Long restrictionId = restriction.getId();
        String villeId = restriction.getVilleId();
        restrictionRepository.delete(restriction);
        eventPublisher.publierRestrictionSupprimee(restrictionId, villeId);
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
                statut,
                r.getVilleNom()  // EN DERNIÈRE POSITION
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
