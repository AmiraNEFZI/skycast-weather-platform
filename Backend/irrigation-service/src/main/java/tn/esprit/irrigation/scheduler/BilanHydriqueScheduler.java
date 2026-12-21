package tn.esprit.irrigation.scheduler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import tn.esprit.irrigation.service.BilanHydriqueService;

@Component
@RequiredArgsConstructor
@Slf4j
public class BilanHydriqueScheduler {

    private final BilanHydriqueService bilanHydriqueService;

    @Value("${irrigation.scheduler.enabled:true}")
    private boolean schedulerActif;

    @Scheduled(cron = "${irrigation.cron}")
    public void calculerBilanQuotidien() {
        if (!schedulerActif) {
            log.debug("Scheduler désactivé sur cette instance");
            return;
        }

        log.info("Démarrage du calcul du bilan hydrique quotidien");
        int bilansCreés = bilanHydriqueService.calculerPourToutesParcelles();
        log.info("Calcul du bilan hydrique quotidien terminé : {} bilan(s) créé(s)", bilansCreés);
    }

    @Scheduled(cron = "${irrigation.purge-cron}")
    public void purgerAnciensBilans() {
        if (!schedulerActif) {
            log.debug("Scheduler désactivé sur cette instance");
            return;
        }

        log.info("Démarrage de la purge des anciens bilans");
        long supprimés = bilanHydriqueService.purger();
        log.info("Purge terminée : {} bilan(s) supprimé(s)", supprimés);
    }
}
