package com.skycast.favoritespreferences.consumer;

import com.skycast.favoritespreferences.config.RabbitMQConfig;
import com.skycast.favoritespreferences.entity.Favorite;
import com.skycast.favoritespreferences.event.AlertCreatedEvent;
import com.skycast.favoritespreferences.repository.FavoriteRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * CONSUMER de MS4 : reçoit les événements "alert.issued" publiés par MS5
 * (sur la queue ms4.alert-created.queue) et marque les favoris de la ville
 * concernée comme ayant une alerte active.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AlertCreatedConsumer {

    private final FavoriteRepository favoriteRepository;

    @RabbitListener(queues = RabbitMQConfig.ALERT_CREATED_QUEUE)
    public void onAlertCreated(AlertCreatedEvent event) {
        Long cityId = resoudreCityId(event);
        if (cityId == null) {
            log.warn("[MS4] alert.issued ignoré : cityId/villeId absent");
            return;
        }

        log.info("[RabbitMQ -> MS4] alert.issued reçu : alertId={}, cityId={}, ville={}",
            event.getAlertId(), cityId, event.getCityName());

        List<Favorite> favoris = favoriteRepository.findByCityId(cityId);
        for (Favorite favori : favoris) {
            favori.setAlertsEnabled(true);
            favori.setAlertId(event.getAlertId());
            favoriteRepository.save(favori);
        }

        log.info("[MS4] {} favori(s) mis à jour pour cityId={} (alertsEnabled=true)",
            favoris.size(), cityId);
    }

    private Long resoudreCityId(AlertCreatedEvent event) {
        if (event == null) {
            return null;
        }
        if (event.getCityId() != null) {
            return event.getCityId();
        }
        String villeId = event.getVilleId();
        if (villeId == null || villeId.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(villeId.trim());
        } catch (NumberFormatException e) {
            log.warn("[MS4] villeId non numérique ignoré : {}", villeId);
            return null;
        }
    }
}
