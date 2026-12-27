package tn.esprit.notificationalert.Consumer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import tn.esprit.notificationalert.Config.ForecastRabbitMQConfig;
import tn.esprit.notificationalert.Service.AlertePubliqueVilleService;
import tn.esprit.notificationalert.Service.ForecastAlertService;
import tn.esprit.notificationalert.event.PrevisionsActualiseesEvent;
import tn.esprit.notificationalert.forecast.ForecastSnapshotProvider;

@Component
@Profile({"forecast-fixtures", "forecast-rest"})
public class PrevisionsActualiseesConsumer {

    private static final Logger log =
            LoggerFactory.getLogger(PrevisionsActualiseesConsumer.class);

    private final ForecastSnapshotProvider provider;
    private final ForecastAlertService service;
    private final AlertePubliqueVilleService alertesPubliques;

    public PrevisionsActualiseesConsumer(
            ForecastSnapshotProvider provider,
            ForecastAlertService service,
            AlertePubliqueVilleService alertesPubliques) {
        this.provider = provider;
        this.service = service;
        this.alertesPubliques = alertesPubliques;
        log.info("Fournisseur de prévisions actif : {}",
                provider.getClass().getSimpleName());
    }

    @RabbitListener(queues = ForecastRabbitMQConfig.QUEUE)
    public void recevoir(PrevisionsActualiseesEvent event) {
        try {
            var snapshot = provider.charger(event);
            int evenementsPublics = alertesPubliques.traiter(snapshot);
            int nombre = service.traiter(snapshot);
            log.info("previsions.actualisees : fournisseur={}, ville={}, "
                            + "snapshot={}, alertes publiques émises={}, "
                            + "notifications personnelles créées={}",
                    provider.getClass().getSimpleName(),
                    snapshot.localisationId(), snapshot.identifiant(),
                    evenementsPublics, nombre);
        } catch (IllegalArgumentException exception) {
            log.warn("Événement de prévisions rejeté : {}", exception.getMessage());
            throw new AmqpRejectAndDontRequeueException(
                    "Événement de prévisions invalide.", exception);
        }
    }
}
