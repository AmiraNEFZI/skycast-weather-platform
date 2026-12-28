package tn.esprit.airqualityuvservice.scheduler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.airqualityuvservice.model.ReleveAirQualityUV;
import tn.esprit.airqualityuvservice.service.AirQualityService;

import java.util.List;

@Component
@ConditionalOnProperty(
        name = "air-quality.scheduler.enabled",
        havingValue = "true"
)
public class AirQualityScheduler {

    private static final Logger log =
            LoggerFactory.getLogger(AirQualityScheduler.class);

    private final AirQualityService service;
    private final List<Long> villeIds;

    public AirQualityScheduler(
            AirQualityService service,
            @Value("${air-quality.scheduler.city-ids:1}")
            List<Long> villeIds) {

        this.service = service;
        this.villeIds = villeIds;
    }

    @Scheduled(
            cron = "${air-quality.scheduler.cron}",
            zone = "UTC"
    )
    public void synchroniserMesures() {

        log.info(
                "Debut synchronisation automatique de {} villes",
                villeIds.size()
        );

        int succes = 0;
        int ignorees = 0;
        int echecs = 0;

        for (Long villeId : villeIds) {

            try {

                ReleveAirQualityUV releve = service.sync(villeId);

                log.info(
                        "Ville {} synchronisee - AQI {} - UV {}",
                        villeId,
                        releve.getUsAqi(),
                        releve.getUvIndex()
                );

                succes++;

            } catch (ResponseStatusException e) {

                if (e.getStatusCode().value() == HttpStatus.NOT_FOUND.value()) {
                    log.warn(
                            "Ville {} introuvable dans MS1 (supprimee ?) - synchronisation ignoree",
                            villeId
                    );
                    ignorees++;
                } else {
                    log.error(
                            "Echec synchronisation de la ville {}",
                            villeId,
                            e
                    );
                    echecs++;
                }

            } catch (Exception e) {

                log.error(
                        "Echec synchronisation de la ville {}",
                        villeId,
                        e
                );

                echecs++;
            }
        }

        log.info(
                "Fin synchronisation - Succes : {} - Ignorees : {} - Echecs : {}",
                succes,
                ignorees,
                echecs
        );
    }
}