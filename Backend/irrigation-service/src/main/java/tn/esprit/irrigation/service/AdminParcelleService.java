package tn.esprit.irrigation.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import tn.esprit.irrigation.dto.AdminParcelleResponse;
import tn.esprit.irrigation.entity.Parcelle;
import tn.esprit.irrigation.enums.StatutParcelle;
import tn.esprit.irrigation.repository.ParcelleRepository;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Service admin pour consultation des parcelles de tous les utilisateurs.
 * Lecture seule : pas de modification/suppression (propriété de l'agriculteur).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminParcelleService {

    private final ParcelleRepository parcelleRepository;
    private final tn.esprit.irrigation.repository.BilanHydriqueRepository bilanHydriqueRepository;

    /**
     * Liste toutes les parcelles avec filtres optionnels.
     *
     * @param villeId filtre par ville (optionnel)
     * @param statut  filtre par statut (optionnel)
     * @return liste des parcelles enrichies avec userId
     */
    public List<AdminParcelleResponse> listerParcelles(String villeId, StatutParcelle statut) {
        List<Parcelle> parcelles;

        if (villeId != null && !villeId.isBlank() && statut != null) {
            parcelles = parcelleRepository.findByVilleIdAndStatut(villeId, statut);
            log.info("[Admin] Liste parcelles : villeId={}, statut={} → {} résultats", villeId, statut, parcelles.size());
        } else if (villeId != null && !villeId.isBlank()) {
            parcelles = parcelleRepository.findByVilleId(villeId);
            log.info("[Admin] Liste parcelles : villeId={} → {} résultats", villeId, parcelles.size());
        } else if (statut != null) {
            parcelles = parcelleRepository.findByStatut(statut);
            log.info("[Admin] Liste parcelles : statut={} → {} résultats", statut, parcelles.size());
        } else {
            parcelles = parcelleRepository.findAllByOrderByIdDesc();
            log.info("[Admin] Liste toutes parcelles → {} résultats", parcelles.size());
        }

        return parcelles.stream()
                .map(this::toAdminResponse)
                .collect(Collectors.toList());
    }

    private AdminParcelleResponse toAdminResponse(Parcelle p) {
        // Récupérer le dernier bilan
        var dernierBilanOpt = bilanHydriqueRepository.findLastBilanByParcelleId(p.getId());
        
        Double reserveMm = null;
        Integer tauxRemplissage = null;
        tn.esprit.irrigation.dto.BilanResponse dernierBilan = null;
        
        if (dernierBilanOpt.isPresent()) {
            var bilan = dernierBilanOpt.get();
            reserveMm = bilan.getReserveMm();
            tauxRemplissage = bilan.getTauxRemplissage();
            
            dernierBilan = new tn.esprit.irrigation.dto.BilanResponse(
                    bilan.getId(),
                    bilan.getParcelle().getId(),
                    bilan.getDateBilan(),
                    bilan.getStade(),
                    bilan.getEt0Mm(),
                    bilan.getKc(),
                    bilan.getEtcMm(),
                    bilan.getPluieMm(),
                    bilan.getIrrigationMm(),
                    bilan.getDrainageMm(),
                    bilan.getReserveMm(),
                    bilan.getTauxRemplissage(),
                    bilan.getAutonomieJours()
            );
        }
        
        return new AdminParcelleResponse(
                p.getId(),
                p.getUserId(),
                p.getNom(),
                p.getVilleId(),
                p.getLatitude(),
                p.getLongitude(),
                p.getCulture() != null ? p.getCulture().getId() : null,
                p.getCulture() != null ? p.getCulture().getNom() : null,
                p.getSurfaceHa(),
                p.getDateSemis(),
                p.getTypeSol(),
                p.getModeIrrigation(),
                p.getDebitPompeM3h(),
                p.getStatut(),
                reserveMm,
                tauxRemplissage,
                dernierBilan,
                p.getProprietaireNom(),
                p.getVilleNom()  // EN DERNIÈRE POSITION
        );
    }
}
