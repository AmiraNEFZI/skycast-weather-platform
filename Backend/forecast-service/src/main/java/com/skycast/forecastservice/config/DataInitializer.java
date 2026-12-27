package com.skycast.forecastservice.config;

import com.skycast.forecastservice.document.*;
import com.skycast.forecastservice.enums.*;
import com.skycast.forecastservice.repository.*;
import com.skycast.forecastservice.service.SynchronisationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Initialise automatiquement MS3 au démarrage avec:
 * 1. Configurations de synchronisation pour les villes principales
 * 2. Première synchronisation automatique pour avoir des données immédiatement
 * 
 * Désactiver avec: app.demo-data.enabled=false
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final PrevisionHoraireRepository horaireRepo;
    private final PrevisionQuotidienneRepository quotidienneRepo;
    private final ActivitePlanifieeRepository activiteRepo;
    private final ConfigurationSynchronisationRepository configRepo;
    private final SynchronisationService synchronisationService;

    @Value("${app.demo-data.enabled:true}")
    private boolean demoDataEnabled;

    @Value("${app.demo-data.auto-sync:true}")
    private boolean autoSyncEnabled;

    @Override
    public void run(String... args) {
        if (!demoDataEnabled) {
            log.info("╔════════════════════════════════════════════════════════════╗");
            log.info("║  [MS3] Demo data DISABLED - Database not initialized      ║");
            log.info("║  Enable with: app.demo-data.enabled=true                  ║");
            log.info("╚════════════════════════════════════════════════════════════╝");
            return;
        }

        // Check if database already has configurations
        if (configRepo.count() > 0) {
            log.info("╔════════════════════════════════════════════════════════════╗");
            log.info("║  [MS3] Database already initialized - Skipping demo data   ║");
            log.info("║  Current sync configs: {}                                   ║", configRepo.count());
            log.info("║  Current forecasts: {} hourly, {} daily                     ║", 
                horaireRepo.count(), quotidienneRepo.count());
            log.info("╚════════════════════════════════════════════════════════════╝");
            return;
        }

        log.info("╔════════════════════════════════════════════════════════════╗");
        log.info("║            MS3 AUTOMATIC INITIALIZATION                    ║");
        log.info("╚════════════════════════════════════════════════════════════╝");

        // ── Villes principales (IDs conformes au contrat MS1) ────────────────
        List<String> mainCities = List.of(
            "1",  // Tunis
            "2",  // Sousse  
            "3",  // Sfax
            "4",  // Kairouan
            "5"   // Bizerte
        );

        log.info("→ Creating sync configurations for {} main cities...", mainCities.size());

        // Create sync configurations for main cities
        mainCities.forEach(cityId -> {
            ConfigurationSynchronisation config = ConfigurationSynchronisation.builder()
                .villeId(cityId)
                .active(true)
                .frequenceHeures(6)  // Every 6 hours
                .joursPrevision(7)   // 7 days forecast
                .derniereSynchro(null)
                .statutDerniereSynchro(null)
                .modifiePar("system-auto-init")
                .build();
            
            configRepo.save(config);
            log.info("  ✓ Sync config created for city {}", cityId);
        });

        log.info("✓ {} sync configurations created successfully", mainCities.size());

        // ── Automatic Initial Synchronization ────────────────────────────────
        if (autoSyncEnabled) {
            log.info("\n→ Launching initial synchronization for all cities...");
            log.info("  (This may take 10-30 seconds depending on network speed)");
            
            int successCount = 0;
            int failCount = 0;

            for (String cityId : mainCities) {
                try {
                    log.info("  → Synchronizing city {}...", cityId);
                    synchronisationService.forcerSynchronisation(cityId);
                    successCount++;
                    log.info("    ✓ City {} synchronized successfully", cityId);
                    
                    // Small delay to avoid rate limiting
                    Thread.sleep(500);
                    
                } catch (Exception e) {
                    failCount++;
                    log.warn("    ✗ Failed to sync city {}: {}", cityId, e.getMessage());
                    log.info("      (City might not exist in MS1, or OpenMeteo API unavailable)");
                }
            }

            // Final summary
            long totalHourly = horaireRepo.count();
            long totalDaily = quotidienneRepo.count();

            log.info("\n╔════════════════════════════════════════════════════════════╗");
            log.info("║           INITIALIZATION COMPLETE                          ║");
            log.info("╠════════════════════════════════════════════════════════════╣");
            log.info("║  Sync configs created: {}                                   ║", mainCities.size());
            log.info("║  Cities synchronized:  {} success, {} failed                ║", successCount, failCount);
            log.info("║  Forecasts imported:   {} hourly, {} daily                  ║", totalHourly, totalDaily);
            log.info("╠════════════════════════════════════════════════════════════╣");
            if (totalHourly > 0 || totalDaily > 0) {
                log.info("║  ✓ MS3 is READY! Forecasts available immediately          ║");
            } else {
                log.info("║  ⚠ No forecasts imported - Check MS1 and OpenMeteo API    ║");
            }
            log.info("╚════════════════════════════════════════════════════════════╝");

        } else {
            log.info("\n╔════════════════════════════════════════════════════════════╗");
            log.info("║  Auto-sync DISABLED - Run manual sync:                    ║");
            log.info("║  POST /api/admin/sync/1 (requires admin JWT token)        ║");
            log.info("║  Or enable with: app.demo-data.auto-sync=true             ║");
            log.info("╚════════════════════════════════════════════════════════════╝");
        }
    }
}
