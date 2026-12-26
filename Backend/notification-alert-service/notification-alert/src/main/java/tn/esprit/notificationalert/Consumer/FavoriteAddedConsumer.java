package tn.esprit.notificationalert.Consumer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tn.esprit.notificationalert.Config.RabbitMQConfig;
import tn.esprit.notificationalert.Entity.Notification;
import tn.esprit.notificationalert.Service.NotificationService;
import tn.esprit.notificationalert.event.FavoriteAddedEvent;

@Component
public class FavoriteAddedConsumer {

    private static final Logger log =
            LoggerFactory.getLogger(FavoriteAddedConsumer.class);

    private final NotificationService notificationService;

    public FavoriteAddedConsumer(
            NotificationService notificationService) {

        this.notificationService = notificationService;
    }

    @RabbitListener(queues = RabbitMQConfig.FAVORITE_ADDED_QUEUE)
    public void recevoir(FavoriteAddedEvent event) {

        verifierEvenement(event);

        Notification notification =
                notificationService.creerPourFavori(
                        event.userId(),
                        event.favoriteId(),
                        event.cityName());

        log.info(
                "favorite.added traité : favoriteId={}, notificationId={}",
                event.favoriteId(),
                notification.getId());
    }

    private void verifierEvenement(FavoriteAddedEvent event) {

        if (event == null
                || estVide(event.favoriteId())
                || estVide(event.userId())
                || event.cityId() == null
                || event.cityId() <= 0
                || estVide(event.cityName())
                || event.occurredAt() == null) {

            throw new AmqpRejectAndDontRequeueException(
                    "Événement favorite.added incomplet ou invalide.");
        }
    }

    private boolean estVide(String valeur) {
        return valeur == null || valeur.isBlank();
    }
}