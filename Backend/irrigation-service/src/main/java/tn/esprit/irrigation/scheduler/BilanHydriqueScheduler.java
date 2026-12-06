package tn.esprit.irrigation.scheduler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class BilanHydriqueScheduler {

    @Value("${irrigation.scheduler.enabled:true}")
    private boolean schedulerActif;

    // TODO: Injecter votre service de bilan hydrique ici
    // private final BilanHydriqueService bilanHydriqueService;

    @Scheduled(cron = "${irrigation.cron}")
    public void calculerBilanQuotidien() {
        if (!schedulerActif) {
            log.debug("Scheduler désactivé sur cette instance");
            return;   // seule l'instance 1 calcule
        }

        log.info("Démarrage du calcul du bilan hydrique quotidien");
        
        // TODO: Appeler votre service de bilan existant
        // bilanHydriqueService.calculerBilanPourToutesParcelles();
        
        log.info("Calcul du bilan hydrique quotidien terminé");
    }
}
