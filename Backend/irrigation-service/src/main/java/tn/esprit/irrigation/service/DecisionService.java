package tn.esprit.irrigation.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.irrigation.client.ForecastClient;
import tn.esprit.irrigation.dto.DecisionResponse;
import tn.esprit.irrigation.dto.RestrictionResponse;
import tn.esprit.irrigation.entity.BilanHydrique;
import tn.esprit.irrigation.entity.Culture;
import tn.esprit.irrigation.entity.Irrigation;
import tn.esprit.irrigation.entity.Parcelle;
import tn.esprit.irrigation.entity.RestrictionIrrigation;
import tn.esprit.irrigation.repository.BilanHydriqueRepository;
import tn.esprit.irrigation.repository.IrrigationRepository;
import tn.esprit.irrigation.repository.ParcelleRepository;
import tn.esprit.irrigation.repository.RestrictionIrrigationRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class DecisionService {

    private final ParcelleRepository parcelleRepository;
    private final BilanHydriqueRepository bilanHydriqueRepository;
    private final IrrigationRepository irrigationRepository;
    private final RestrictionIrrigationRepository restrictionRepository;
    private final ForecastClient forecastClient;

    public DecisionResponse decider(Long parcelleId, String userId) {
        Parcelle parcelle = parcelleRepository.findByIdAndUserId(parcelleId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Parcelle introuvable"));

        Culture culture = parcelle.getCulture();
        double ru = parcelle.getReserveUtileMm() != null ? parcelle.getReserveUtileMm()
                : BilanCalculator.reserveUtileMm(parcelle.getTypeSol(), culture);
        double seuilMm = BilanCalculator.seuilMm(culture, ru);

        // 1. Calculer la réserve estimée
        Optional<BilanHydrique> dernierBilanOpt = bilanHydriqueRepository.findLastBilanByParcelleId(parcelleId);
        double reserveEstimee;
        
        if (dernierBilanOpt.isPresent()) {
            BilanHydrique dernierBilan = dernierBilanOpt.get();
            reserveEstimee = dernierBilan.getReserveMm();
            
            // Ajouter les irrigations postérieures ou égales au dernier bilan (inclut le jour du bilan)
            List<Irrigation> irrigationsPostérieures = irrigationRepository
                    .findByParcelleIdAndDateIrrigationGreaterThanEqual(parcelleId, dernierBilan.getDateBilan());
            
            for (Irrigation irrig : irrigationsPostérieures) {
                reserveEstimee += irrig.getQuantiteMm() != null ? irrig.getQuantiteMm() : 0.0;
            }
            
            // Plafonner à RU
            reserveEstimee = Math.min(reserveEstimee, ru);
        } else {
            // Pas de bilan : supposer RU (sol à pleine capacité)
            reserveEstimee = ru;
        }

        int tauxRemplissage = (int) Math.round(reserveEstimee / ru * 100.0);

        // 2. Vérifier restriction active (AVANT d'appeler météo)
        LocalDate today = LocalDate.now();
        List<RestrictionIrrigation> restrictionsActives = restrictionRepository.findActivesAt(parcelle.getVilleId(), today);
        
        if (!restrictionsActives.isEmpty()) {
            RestrictionIrrigation restriction = restrictionsActives.get(0);
            RestrictionResponse restrictionResp = new RestrictionResponse(
                    restriction.getId(),
                    restriction.getVilleId(),
                    restriction.getDateDebut(),
                    restriction.getDateFin(),
                    restriction.getMotif(),
                    restriction.getCreePar(),
                    "ACTIVE",
                    restriction.getVilleNom()  // villeNom ajouté
            );
            
            String message = "Irrigation interdite : " + restriction.getMotif() 
                    + " (jusqu'au " + restriction.getDateFin() + ")";
            
            // Ne pas appeler météo si RESTREINT (inutile et évite avertissement "INDISPONIBLE")
            return new DecisionResponse(
                    parcelleId, "RESTREINT", reserveEstimee, seuilMm, tauxRemplissage,
                    "NON_REQUISE", null, null, null, null, null, false, restrictionResp, message
            );
        }

        // 3. Récupérer la prévision météo (uniquement si pas de restriction)
        Integer proba = forecastClient.probaPluie24h(parcelle.getVilleId());
        String prevision = proba == null ? "INDISPONIBLE" : "DISPONIBLE";

        // 4. Réserve >= seuil : pas besoin d'irriguer
        if (reserveEstimee >= seuilMm) {
            return new DecisionResponse(
                    parcelleId, "PAS_BESOIN", reserveEstimee, seuilMm, tauxRemplissage,
                    prevision, proba, null, null, null, null, false, null,
                    "La réserve en eau est suffisante"
            );
        }

        // 5. Prévision de pluie et décision

        // Si pluie probable (≥70%) ET réserve ≥ 25% RU : attendre
        if (proba != null && proba >= 70 && reserveEstimee >= 0.25 * ru) {
            String message = "Attendre la pluie annoncée (probabilité " + proba + "%)";
            return new DecisionResponse(
                    parcelleId, "ATTENDRE_PLUIE", reserveEstimee, seuilMm, tauxRemplissage,
                    prevision, proba, null, null, null, null, false, null, message
            );
        }

        // 6. Irriguer : calculer les besoins
        double besoinMm = BilanCalculator.r2(ru - reserveEstimee);
        double volumeM3 = BilanCalculator.volumeM3(besoinMm, parcelle.getSurfaceHa(), parcelle.getModeIrrigation());
        double dureeH = BilanCalculator.dureeHeures(volumeM3, parcelle.getDebitPompeM3h());
        
        String fenetre = "10h-16h";
        boolean repartirSur2Jours = dureeH > 6.0;
        
        String message = repartirSur2Jours 
                ? "Irrigation recommandée sur 2 jours pour optimiser l'absorption"
                : "Irrigation recommandée";

        return new DecisionResponse(
                parcelleId, "IRRIGUER", reserveEstimee, seuilMm, tauxRemplissage,
                prevision, proba, besoinMm, volumeM3, dureeH, fenetre, repartirSur2Jours, null, message
        );
    }
}
