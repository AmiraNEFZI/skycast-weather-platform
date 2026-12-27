package com.skycast.forecastservice.service;

import com.skycast.forecastservice.document.ActivitePlanifiee;
import com.skycast.forecastservice.document.PrevisionHoraire;
import com.skycast.forecastservice.document.PrevisionQuotidienne;
import com.skycast.forecastservice.repository.ActivitePlanifieeRepository;
import com.skycast.forecastservice.repository.PrevisionHoraireRepository;
import com.skycast.forecastservice.repository.PrevisionQuotidienneRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Tâches automatiques de MS3 :
 *  - Synchronisation périodique des villes actives.
 *  - Nettoyage des prévisions passées et activités terminées depuis > 30 jours.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SchedulerService {

    private final SynchronisationService synchronisationService;
    private final PrevisionHoraireRepository previsionHoraireRepository;
    private final PrevisionQuotidienneRepository previsionQuotidienneRepository;
    private final ActivitePlanifieeRepository activitePlanifieeRepository;

    /** Vérifie toutes les 30 minutes quelles villes doivent être synchronisées. Initial delay: 1 minute. */
    @Scheduled(fixedDelayString = "PT30M", initialDelayString = "PT1M")
    public void synchroniserVillesDues() {
        log.info("[MS3][Scheduler] Vérification des synchronisations dues...");
        try {
            synchronisationService.synchroniserVillesDues();
        } catch (Exception e) {
            log.error("[MS3][Scheduler] Erreur lors de la synchronisation automatique : {}", e.getMessage());
        }
    }

    /** Nettoyage quotidien à 2h du matin. */
    @Scheduled(cron = "0 0 2 * * *")
    public void nettoyerDonneesObsoletes() {
        log.info("[MS3][Scheduler] Nettoyage des données obsolètes...");

        // Supprimer les prévisions horaires passées (avant maintenant)
        List<PrevisionHoraire> horairesPasses = previsionHoraireRepository
                .findByDateHeureBefore(LocalDateTime.now());
        if (!horairesPasses.isEmpty()) {
            previsionHoraireRepository.deleteAll(horairesPasses);
            log.info("[MS3][Scheduler] {} prévision(s) horaire(s) supprimée(s)", horairesPasses.size());
        }

        // Supprimer les prévisions quotidiennes passées (avant aujourd'hui)
        List<PrevisionQuotidienne> quotidiennesPassees = previsionQuotidienneRepository
                .findByDateBefore(LocalDate.now());
        if (!quotidiennesPassees.isEmpty()) {
            previsionQuotidienneRepository.deleteAll(quotidiennesPassees);
            log.info("[MS3][Scheduler] {} prévision(s) quotidienne(s) supprimée(s)", quotidiennesPassees.size());
        }

        // Supprimer les activités terminées depuis plus de 30 jours
        List<ActivitePlanifiee> activitesOld = activitePlanifieeRepository
                .findByDateActiviteBefore(LocalDate.now().minusDays(30));
        if (!activitesOld.isEmpty()) {
            activitePlanifieeRepository.deleteAll(activitesOld);
            log.info("[MS3][Scheduler] {} activité(s) ancienne(s) supprimée(s)", activitesOld.size());
        }
    }
}
