package tn.esprit.irrigation.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.irrigation.client.MeteoJour;
import tn.esprit.irrigation.client.OpenMeteoClient;
import tn.esprit.irrigation.entity.BilanHydrique;
import tn.esprit.irrigation.entity.Culture;
import tn.esprit.irrigation.entity.Parcelle;
import tn.esprit.irrigation.enums.StatutParcelle;
import tn.esprit.irrigation.event.IrrigationEventPublisher;
import tn.esprit.irrigation.repository.BilanHydriqueRepository;
import tn.esprit.irrigation.repository.IrrigationRepository;
import tn.esprit.irrigation.repository.ParcelleRepository;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class BilanHydriqueService {

    private final ParcelleRepository parcelleRepository;
    private final BilanHydriqueRepository bilanHydriqueRepository;
    private final IrrigationRepository irrigationRepository;
    private final OpenMeteoClient openMeteoClient;
    private final IrrigationEventPublisher eventPublisher;

    @Value("${irrigation.bilan.max-rattrapage-jours:30}")
    private int maxRattrapageJours;

    @Value("${irrigation.bilan.retention-jours:90}")
    private int retentionJours;

    /**
     * Recalcule les bilans depuis une date donnée.
     * Utilisé après création/modification/suppression d'irrigation pour mettre à jour les bilans concernés.
     * 
     * @param parcelle La parcelle concernée
     * @param dateDebut Date à partir de laquelle recalculer (incluse)
     */
    @Transactional
    public void recalculerDepuis(Parcelle parcelle, LocalDate dateDebut) {
        LocalDate hier = LocalDate.now().minusDays(1);
        
        // Si la date est dans le futur ou après hier, rien à recalculer
        if (dateDebut.isAfter(hier)) {
            log.info("Parcelle {} : date {} dans le futur, pas de recalcul nécessaire", parcelle.getId(), dateDebut);
            return;
        }

        // Trouver le dernier bilan existant
        Optional<BilanHydrique> dernierOpt = bilanHydriqueRepository.findLastBilanByParcelleId(parcelle.getId());
        
        // Si aucun bilan, laisser calculerPourParcelle gérer le calcul initial
        if (dernierOpt.isEmpty()) {
            log.info("Parcelle {} : aucun bilan existant, appel calculerPourParcelle", parcelle.getId());
            calculerPourParcelle(parcelle);
            return;
        }
        
        // Si la date d'irrigation est après le dernier bilan, laisser calculerPourParcelle faire le rattrapage
        if (dateDebut.isAfter(dernierOpt.get().getDateBilan())) {
            log.info("Parcelle {} : date {} après dernier bilan {}, appel calculerPourParcelle", 
                    parcelle.getId(), dateDebut, dernierOpt.get().getDateBilan());
            calculerPourParcelle(parcelle);
            return;
        }

        // Supprimer tous les bilans depuis dateDebut
        long supprimés = bilanHydriqueRepository.deleteByParcelleIdAndDateBilanGreaterThanEqual(parcelle.getId(), dateDebut);
        log.info("Parcelle {} : {} bilan(s) supprimé(s) depuis {} pour recalcul", parcelle.getId(), supprimés, dateDebut);

        // Recalculer depuis dateDebut
        calculerDepuisDate(parcelle, dateDebut, hier);
    }

    /**
     * Calcule les bilans depuis une date donnée (utilise les données météo déjà récupérées).
     */
    @Transactional
    protected void calculerDepuisDate(Parcelle p, LocalDate dateDebut, LocalDate dateFin) {
        Culture culture = p.getCulture();
        Double ru = p.getReserveUtileMm();
        if (ru == null) {
            ru = BilanCalculator.reserveUtileMm(p.getTypeSol(), culture);
        }

        // Réserve de départ : prendre celle du bilan du jour précédent dateDebut
        Optional<BilanHydrique> bilanPrecedent = bilanHydriqueRepository
                .findByParcelleIdAndDateBilan(p.getId(), dateDebut.minusDays(1));
        double reserve = bilanPrecedent.map(BilanHydrique::getReserveMm).orElse(ru);

        // Récupérer les données météo
        int joursPasses = (int) ChronoUnit.DAYS.between(dateDebut, LocalDate.now());
        List<MeteoJour> meteoList;
        try {
            meteoList = openMeteoClient.recuperer(p.getLatitude(), p.getLongitude(), joursPasses);
        } catch (Exception e) {
            log.error("Service météo indisponible pour parcelle {} : {}", p.getId(), e.getMessage());
            return; // On ne peut pas recalculer sans météo
        }

        Map<LocalDate, MeteoJour> meteoMap = meteoList.stream()
                .collect(Collectors.toMap(MeteoJour::date, m -> m));

        double seuilMm = BilanCalculator.seuilMm(culture, ru);
        int dureeCycle = BilanCalculator.dureeCycle(culture);

        for (LocalDate date = dateDebut; !date.isAfter(dateFin); date = date.plusDays(1)) {
            long jourIndex = ChronoUnit.DAYS.between(p.getDateSemis(), date);
            if (jourIndex >= dureeCycle) {
                break;
            }

            MeteoJour meteo = meteoMap.get(date);
            if (meteo == null || meteo.et0Mm() == null || meteo.pluieMm() == null) {
                log.warn("Parcelle {} : données météo manquantes pour le {}", p.getId(), date);
                continue;
            }

            // Somme des irrigations du jour
            Double irrigationMm = irrigationRepository.sumQuantiteMmByParcelleIdAndDate(p.getId(), date);
            if (irrigationMm == null) irrigationMm = 0.0;

            BilanCalculator.Resultat resultat = BilanCalculator.calculerJour(
                    culture, ru, reserve, jourIndex,
                    meteo.et0Mm(), meteo.pluieMm(), irrigationMm
            );

            BilanHydrique bilan = new BilanHydrique();
            bilan.setParcelle(p);
            bilan.setDateBilan(date);
            bilan.setStade(resultat.stade());
            bilan.setEt0Mm(meteo.et0Mm());
            bilan.setKc(resultat.kc());
            bilan.setEtcMm(resultat.etcMm());
            bilan.setPluieMm(meteo.pluieMm());
            bilan.setIrrigationMm(irrigationMm);
            bilan.setDrainageMm(resultat.drainageMm());
            bilan.setReserveMm(resultat.reserveMm());
            bilan.setTauxRemplissage(resultat.tauxRemplissage());
            bilan.setAutonomieJours(resultat.autonomieJours());

            bilanHydriqueRepository.save(bilan);
            reserve = resultat.reserveMm();

            if (date.equals(dateFin) && resultat.reserveMm() < seuilMm) {
                eventPublisher.publierReserveBasse(
                        p.getUserId(), p.getId(), p.getNom(),
                        resultat.reserveMm(), seuilMm, resultat.tauxRemplissage(), date
                );
            }
        }

        log.info("Parcelle {} : bilans recalculés de {} à {}", p.getId(), dateDebut, dateFin);
    }

    /**
     * Calcul du bilan hydrique pour une parcelle, avec rattrapage idempotent jusqu'à HIER.
     * Retourne la liste des bilans créés (peut être vide si déjà à jour ou parcelle terminée).
     */
    @Transactional
    public List<BilanHydrique> calculerPourParcelle(Parcelle p) {
        List<BilanHydrique> bilansCreés = new ArrayList<>();

        // 1. Hier = limite de calcul (aujourd'hui n'est pas terminé)
        LocalDate hier = LocalDate.now().minusDays(1);

        // Si parcelle terminée ou semis futur, rien à calculer
        if (p.getStatut() != StatutParcelle.ACTIVE || p.getDateSemis().isAfter(hier)) {
            return bilansCreés;
        }

        // 2. Trouver le dernier bilan et déterminer la date de début
        Optional<BilanHydrique> dernierOpt = bilanHydriqueRepository.findLastBilanByParcelleId(p.getId());
        LocalDate debut = dernierOpt.map(b -> b.getDateBilan().plusDays(1)).orElse(p.getDateSemis());

        // Si déjà à jour (debut > hier), rien à faire
        if (debut.isAfter(hier)) {
            return bilansCreés;
        }

        // Limiter la fenêtre de rattrapage pour éviter de charger trop de données météo
        long joursACalculer = ChronoUnit.DAYS.between(debut, hier) + 1;
        if (joursACalculer > maxRattrapageJours) {
            debut = hier.minusDays(maxRattrapageJours - 1);
            log.warn("Parcelle {} : rattrapage limité à {} jours (depuis {})", p.getId(), maxRattrapageJours, debut);
        }

        // 3. Réserve utile (calculer si null)
        Culture culture = p.getCulture();
        Double ru = p.getReserveUtileMm();
        if (ru == null) {
            ru = BilanCalculator.reserveUtileMm(p.getTypeSol(), culture);
            p.setReserveUtileMm(ru);
            parcelleRepository.save(p);
            log.info("Parcelle {} : RU calculée = {} mm", p.getId(), ru);
        }

        // Réserve de départ : soit la réserve du dernier bilan, soit RU (sol à pleine capacité au semis)
        double reserve = dernierOpt.map(BilanHydrique::getReserveMm).orElse(ru);

        // 4. Récupérer les données météo
        int joursPasses = (int) ChronoUnit.DAYS.between(debut, LocalDate.now());
        List<MeteoJour> meteoList;
        try {
            meteoList = openMeteoClient.recuperer(p.getLatitude(), p.getLongitude(), joursPasses);
        } catch (Exception e) {
            log.error("Service météo indisponible pour parcelle {} : {}", p.getId(), e.getMessage());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Service météo indisponible");
        }

        // Créer une map date → météo pour accès rapide
        Map<LocalDate, MeteoJour> meteoMap = meteoList.stream()
                .collect(Collectors.toMap(MeteoJour::date, m -> m));

        // 5. Calculer jour par jour
        double seuilMm = BilanCalculator.seuilMm(culture, ru);
        int dureeCycle = BilanCalculator.dureeCycle(culture);

        for (LocalDate date = debut; !date.isAfter(hier); date = date.plusDays(1)) {
            // Vérifier si la parcelle a dépassé son cycle
            long jourIndex = ChronoUnit.DAYS.between(p.getDateSemis(), date);
            if (jourIndex >= dureeCycle) {
                p.setStatut(StatutParcelle.TERMINEE);
                parcelleRepository.save(p);
                log.info("Parcelle {} terminée : cycle de {} jours atteint", p.getId(), dureeCycle);
                break;
            }

            // Vérifier si les données météo sont disponibles
            MeteoJour meteo = meteoMap.get(date);
            if (meteo == null || meteo.et0Mm() == null || meteo.pluieMm() == null) {
                log.warn("Parcelle {} : données météo manquantes pour le {}, jour ignoré", p.getId(), date);
                continue;
            }

            // Vérifier si le bilan existe déjà
            Optional<BilanHydrique> existant = bilanHydriqueRepository.findByParcelleIdAndDateBilan(p.getId(), date);
            if (existant.isPresent()) {
                // Supprimer le bilan existant pour le recalculer (prend en compte les irrigations ajoutées après)
                bilanHydriqueRepository.delete(existant.get());
                log.info("Parcelle {} : bilan du {} supprimé pour recalcul", p.getId(), date);
            }

            // Somme des irrigations du jour (null → 0)
            Double irrigationMm = irrigationRepository.sumQuantiteMmByParcelleIdAndDate(p.getId(), date);
            if (irrigationMm == null) irrigationMm = 0.0;

            // Calcul du bilan avec BilanCalculator
            BilanCalculator.Resultat resultat = BilanCalculator.calculerJour(
                    culture, ru, reserve, jourIndex,
                    meteo.et0Mm(), meteo.pluieMm(), irrigationMm
            );

            // Créer et sauvegarder le bilan
            BilanHydrique bilan = new BilanHydrique();
            bilan.setParcelle(p);
            bilan.setDateBilan(date);
            bilan.setStade(resultat.stade());
            bilan.setEt0Mm(meteo.et0Mm());
            bilan.setKc(resultat.kc());
            bilan.setEtcMm(resultat.etcMm());
            bilan.setPluieMm(meteo.pluieMm());
            bilan.setIrrigationMm(irrigationMm);
            bilan.setDrainageMm(resultat.drainageMm());
            bilan.setReserveMm(resultat.reserveMm());
            bilan.setTauxRemplissage(resultat.tauxRemplissage());
            bilan.setAutonomieJours(resultat.autonomieJours());

            bilanHydriqueRepository.save(bilan);
            bilansCreés.add(bilan);

            // Publier événement bilan
            eventPublisher.publierBilan(
                    p.getId(), p.getUserId(), p.getVilleId(), p.getVilleNom(), culture.getNom(), date,
                    meteo.et0Mm(), meteo.pluieMm(), resultat.etcMm(), irrigationMm,
                    resultat.reserveMm(), resultat.tauxRemplissage()
            );

            // Mettre à jour la réserve pour le jour suivant
            reserve = resultat.reserveMm();

            // Si c'est le dernier jour (hier) et réserve basse → publier alerte
            if (date.equals(hier) && resultat.reserveMm() < seuilMm) {
                eventPublisher.publierReserveBasse(
                        p.getUserId(), p.getId(), p.getNom(),
                        resultat.reserveMm(), seuilMm, resultat.tauxRemplissage(), date
                );
            }
        }

        log.info("Parcelle {} : {} bilan(s) créé(s) de {} à {}", p.getId(), bilansCreés.size(), debut, hier);
        return bilansCreés;
    }

    /**
     * Calcule le bilan pour toutes les parcelles actives.
     * Retourne le nombre total de bilans créés.
     */
    @Transactional
    public int calculerPourToutesParcelles() {
        List<Parcelle> parcelles = parcelleRepository.findByStatut(StatutParcelle.ACTIVE);
        int totalBilans = 0;
        int parcellesTraitees = 0;
        int parcellesErreur = 0;

        log.info("Début du calcul pour {} parcelle(s) active(s)", parcelles.size());

        for (Parcelle p : parcelles) {
            try {
                List<BilanHydrique> bilans = calculerPourParcelle(p);
                totalBilans += bilans.size();
                parcellesTraitees++;
            } catch (Exception e) {
                parcellesErreur++;
                log.error("Erreur lors du calcul du bilan pour parcelle {} : {}", p.getId(), e.getMessage(), e);
            }
        }

        log.info("Calcul terminé : {} parcelles traitées, {} en erreur, {} bilans créés",
                parcellesTraitees, parcellesErreur, totalBilans);
        return totalBilans;
    }

    /**
     * Purge les anciens bilans selon la rétention configurée.
     * Retourne le nombre de bilans supprimés.
     */
    @Transactional
    public long purger() {
        LocalDate dateLimit = LocalDate.now().minusDays(retentionJours);
        long supprimés = bilanHydriqueRepository.deleteByDateBilanBefore(dateLimit);
        log.info("Purge des bilans : {} enregistrement(s) supprimé(s) (avant {})", supprimés, dateLimit);
        return supprimés;
    }
}
