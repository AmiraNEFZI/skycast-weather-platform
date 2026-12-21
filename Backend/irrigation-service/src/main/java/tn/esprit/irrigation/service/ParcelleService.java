package tn.esprit.irrigation.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.irrigation.dto.BilanResponse;
import tn.esprit.irrigation.dto.ParcelleRequest;
import tn.esprit.irrigation.dto.ParcelleResponse;
import tn.esprit.irrigation.entity.BilanHydrique;
import tn.esprit.irrigation.entity.Culture;
import tn.esprit.irrigation.entity.Parcelle;
import tn.esprit.irrigation.enums.Stade;
import tn.esprit.irrigation.enums.StatutParcelle;
import tn.esprit.irrigation.repository.BilanHydriqueRepository;
import tn.esprit.irrigation.repository.CultureRepository;
import tn.esprit.irrigation.repository.IrrigationRepository;
import tn.esprit.irrigation.repository.ParcelleRepository;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ParcelleService {

    private final ParcelleRepository parcelleRepository;
    private final CultureRepository cultureRepository;
    private final BilanHydriqueRepository bilanHydriqueRepository;
    private final IrrigationRepository irrigationRepository;
    private final tn.esprit.irrigation.util.SecurityUtil securityUtil;
    private final VilleService villeService;

    @Transactional
    public int terminerParVille(String villeId) {
        List<Parcelle> liste = parcelleRepository.findByVilleIdAndStatut(villeId, StatutParcelle.ACTIVE);
        liste.forEach(p -> p.setStatut(StatutParcelle.TERMINEE));
        return liste.size();
    }

    @Transactional
    public ParcelleResponse creer(String userId, ParcelleRequest req) {
        // Validation : date de semis ne peut pas être dans le futur
        if (req.getDateSemis().isAfter(LocalDate.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, 
                    "La date de semis ne peut pas être dans le futur");
        }
        
        Culture culture = cultureRepository.findById(req.getCultureId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Culture introuvable : id=" + req.getCultureId()
                ));

        // Résoudre la ville via MS1 (ou utiliser nom fourni si MS1 désactivé)
        VilleInfo villeInfo = villeService.resoudre(req.getVilleId(), req.getVilleNom());

        Parcelle parcelle = new Parcelle();
        parcelle.setUserId(userId);
        parcelle.setProprietaireNom(securityUtil.nomAffichage()); // Renseigner le nom depuis JWT
        parcelle.setVilleId(villeInfo.villeId());
        parcelle.setVilleNom(villeInfo.nom());
        
        // Utiliser les coordonnées de MS1 si disponibles (source de vérité), sinon celles de la requête
        parcelle.setLatitude(villeInfo.latitude() != null ? villeInfo.latitude() : req.getLatitude());
        parcelle.setLongitude(villeInfo.longitude() != null ? villeInfo.longitude() : req.getLongitude());
        
        parcelle.setNom(req.getNom());
        parcelle.setSurfaceHa(req.getSurfaceHa());
        parcelle.setDateSemis(req.getDateSemis());
        parcelle.setTypeSol(req.getTypeSol());
        parcelle.setModeIrrigation(req.getModeIrrigation());
        parcelle.setDebitPompeM3h(req.getDebitPompeM3h());
        parcelle.setCulture(culture);
        parcelle.setStatut(StatutParcelle.ACTIVE);
        
        // Calculer reserveUtileMm avec BilanCalculator
        double ru = BilanCalculator.reserveUtileMm(req.getTypeSol(), culture);
        parcelle.setReserveUtileMm(ru);

        Parcelle saved = parcelleRepository.save(parcelle);
        return toResponse(saved);
    }

    public List<ParcelleResponse> listerParUtilisateur(String userId, StatutParcelle statut) {
        List<Parcelle> parcelles;
        if (statut != null) {
            parcelles = parcelleRepository.findByUserIdAndStatut(userId, statut);
        } else {
            parcelles = parcelleRepository.findByUserId(userId);
        }
        
        // Remplissage tardif : si proprietaireNom est null, le renseigner
        String nomAffichage = securityUtil.nomAffichage();
        boolean updated = false;
        for (Parcelle p : parcelles) {
            if (p.getProprietaireNom() == null && nomAffichage != null) {
                p.setProprietaireNom(nomAffichage);
                parcelleRepository.save(p);
                updated = true;
            }
        }
        if (updated) {
            log.info("Remplissage tardif : nom propriétaire renseigné pour {} parcelle(s)", parcelles.size());
        }
        
        return parcelles.stream().map(this::toResponse).collect(Collectors.toList());
    }

    public ParcelleResponse getParcelleById(Long id, String userId) {
        Parcelle parcelle = parcelleRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Parcelle introuvable"));
        
        // Remplissage tardif : si proprietaireNom est null, le renseigner
        if (parcelle.getProprietaireNom() == null) {
            String nomAffichage = securityUtil.nomAffichage();
            if (nomAffichage != null) {
                parcelle.setProprietaireNom(nomAffichage);
                parcelleRepository.save(parcelle);
                log.info("Parcelle {} : nom propriétaire renseigné = {}", id, nomAffichage);
            }
        }
        
        return toResponse(parcelle);
    }

    @Transactional
    public ParcelleResponse modifier(Long id, String userId, ParcelleRequest req) {
        // Validation : date de semis ne peut pas être dans le futur
        if (req.getDateSemis().isAfter(LocalDate.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, 
                    "La date de semis ne peut pas être dans le futur");
        }
        
        Parcelle parcelle = parcelleRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Parcelle introuvable"));

        Culture culture = cultureRepository.findById(req.getCultureId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Culture introuvable : id=" + req.getCultureId()
                ));

        // Résoudre la ville via MS1 (ou utiliser nom fourni si MS1 désactivé)
        VilleInfo villeInfo = villeService.resoudre(req.getVilleId(), req.getVilleNom());

        // Recalculer RU si typeSol ou culture changent
        boolean recalculerRU = !parcelle.getTypeSol().equals(req.getTypeSol()) 
                || !parcelle.getCulture().getId().equals(req.getCultureId());

        // Renseigner le nom si absent (remplissage tardif)
        if (parcelle.getProprietaireNom() == null) {
            String nom = securityUtil.nomAffichage();
            if (nom != null) {
                parcelle.setProprietaireNom(nom);
                log.info("Parcelle {} : nom propriétaire renseigné = {}", id, nom);
            }
        }

        parcelle.setVilleId(villeInfo.villeId());
        parcelle.setVilleNom(villeInfo.nom());
        
        // Utiliser les coordonnées de MS1 si disponibles (source de vérité), sinon celles de la requête
        parcelle.setLatitude(villeInfo.latitude() != null ? villeInfo.latitude() : req.getLatitude());
        parcelle.setLongitude(villeInfo.longitude() != null ? villeInfo.longitude() : req.getLongitude());
        
        parcelle.setNom(req.getNom());
        parcelle.setSurfaceHa(req.getSurfaceHa());
        parcelle.setDateSemis(req.getDateSemis());
        parcelle.setTypeSol(req.getTypeSol());
        parcelle.setModeIrrigation(req.getModeIrrigation());
        parcelle.setDebitPompeM3h(req.getDebitPompeM3h());
        parcelle.setCulture(culture);

        if (recalculerRU) {
            double ru = BilanCalculator.reserveUtileMm(req.getTypeSol(), culture);
            parcelle.setReserveUtileMm(ru);
            log.info("Parcelle {} : RU recalculée = {} mm", id, ru);
        }

        Parcelle saved = parcelleRepository.save(parcelle);
        return toResponse(saved);
    }

    @Transactional
    public void supprimer(Long id, String userId) {
        Parcelle parcelle = parcelleRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Parcelle introuvable"));

        // Supprimer d'abord les bilans et irrigations
        bilanHydriqueRepository.deleteByParcelleId(id);
        irrigationRepository.deleteByParcelleId(id);
        
        // Puis supprimer la parcelle
        parcelleRepository.delete(parcelle);
        log.info("Parcelle {} supprimée avec ses bilans et irrigations", id);
    }

    private ParcelleResponse toResponse(Parcelle p) {
        Culture culture = p.getCulture();
        LocalDate today = LocalDate.now();
        long jourCycle = ChronoUnit.DAYS.between(p.getDateSemis(), today);
        if (jourCycle < 0) jourCycle = 0;
        
        int dureeCycle = BilanCalculator.dureeCycle(culture);
        double ru = p.getReserveUtileMm() != null ? p.getReserveUtileMm() : BilanCalculator.reserveUtileMm(p.getTypeSol(), culture);
        double seuilMm = BilanCalculator.seuilMm(culture, ru);
        
        Stade stade = jourCycle < 0 ? Stade.INITIAL : BilanCalculator.stade(culture, jourCycle);
        
        // Dernier bilan
        Optional<BilanHydrique> dernierBilanOpt = bilanHydriqueRepository.findLastBilanByParcelleId(p.getId());
        BilanResponse dernierBilan = dernierBilanOpt.map(this::toBilanResponse).orElse(null);

        return new ParcelleResponse(
                p.getId(),
                p.getNom(),
                p.getVilleId(),
                p.getLatitude(),
                p.getLongitude(),
                culture.getId(),
                culture.getNom(),
                p.getSurfaceHa(),
                p.getDateSemis(),
                p.getTypeSol(),
                p.getModeIrrigation(),
                p.getDebitPompeM3h(),
                ru,
                seuilMm,
                p.getStatut(),
                stade,
                jourCycle,
                dureeCycle,
                dernierBilan,
                p.getUserId(),
                p.getProprietaireNom(),
                p.getVilleNom()  // EN DERNIÈRE POSITION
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
