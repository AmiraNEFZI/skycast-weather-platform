package com.skycast.forecastservice.scheduler;

import com.skycast.forecastservice.service.SynchronisationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Scheduler pour les synchronisations automatiques des prévisions.
 * 
 * Tous les 3 heures: synchronise les villes dont les données sont périmées.
 * À chaque démarrage: synchro des villes actives pour préparer les données fraîches.
 * 
 * Robustesse:
 * - Les erreurs d'une ville ne bloquent pas les autres
 * - Logs détaillés pour le monitoring
 * - Pas de création de duplicatas
 */
@Slf4j
@Component
@EnableScheduling
@ConditionalOnProperty(name = "app.scheduler.sync.enabled", havingValue = "true", matchIfMissing = true)
@RequiredArgsConstructor
public class AutoSyncScheduler {

    private final SynchronisationService synchronisationService;

    @Value("${app.demo-data.enabled:true}")
    private boolean demoDataEnabled;

    @Value("${app.demo-data.auto-sync:true}")
    private boolean demoAutoSyncEnabled;

    /**
     * Synchronisation programmée toutes les 3 heures.
     * Lance à HH:00:00 (top de l'heure), avec décalage pour éviter les pics.
     * 
     * Contrat: Chaque ville est synchro qu'une seule fois même si plusieurs instances tournent.
     * Les modifications administrateur (désactivation de ville) sont respectées.
     */
    @Scheduled(fixedDelay = 10800000, initialDelay = 60000) // 3h = 10800s, start after 1min
    public void synchroniserVillesDuesRegulierement() {
        log.info("[MS3-Scheduler] ▶ Démarrage synchronisation régulière (toutes les 3h)");
        try {
            synchronisationService.synchroniserVillesDues();
            log.info("[MS3-Scheduler] ✓ Synchronisation régulière terminée");
        } catch (Exception e) {
            log.error("[MS3-Scheduler] ✗ Erreur lors de la synchronisation régulière: {}", e.getMessage(), e);
            // Don't rethrow - scheduler should continue
        }
    }

    /**
     * Synchronisation au démarrage pour préparer les données fraîches.
     * Lance une seule fois 2 secondes après que le composant soit prêt.
     * 
     * Les villes avec config active mais sans données reçoivent une première synchro.
     */
    @Scheduled(fixedDelay = Long.MAX_VALUE, initialDelay = 2000) // Once, after 2 seconds
    public void synchroniserAuDemarrage() {
        if (demoDataEnabled && demoAutoSyncEnabled) {
            // DataInitializer effectue deja la synchro initiale sur une base vide.
            log.info("[MS3-Scheduler] Synchronisation initiale deleguee a DataInitializer");
            return;
        }
        log.info("[MS3-Scheduler] ▶ Synchronisation initiale au démarrage");
        try {
            synchronisationService.synchroniserVillesDues();
            log.info("[MS3-Scheduler] ✓ Synchronisation initiale terminée");
        } catch (Exception e) {
            log.warn("[MS3-Scheduler] ✗ Erreur lors de la synchro initiale: {}", e.getMessage());
            // Don't fail startup - forecasts can be loaded on-demand
        }
    }
}
