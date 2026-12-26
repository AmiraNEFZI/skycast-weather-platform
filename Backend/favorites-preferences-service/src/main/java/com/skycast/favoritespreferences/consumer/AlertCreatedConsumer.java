package com.skycast.favoritespreferences.consumer;

import com.skycast.favoritespreferences.config.RabbitMQConfig;
import com.skycast.favoritespreferences.event.AlertCreatedEvent;
import com.skycast.favoritespreferences.repository.FavoriteRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Service;

/**
 * CONSUMER de MS4 : recoit les evenements "alert.created" publies par MS5
 * et marque le favori correspondant comme ayant des alertes activees.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AlertCreatedConsumer {

    private final FavoriteRepository favoriteRepository;

    @RabbitListener(queues = RabbitMQConfig.ALERT_CREATED_QUEUE)
    public void onAlertCreated(AlertCreatedEvent event) {
        log.info("[RabbitMQ -> MS4] alert.created recu : alertId={}, favoriteId={}, ville={}",
            event.getAlertId(), event.getFavoriteId(), event.getCityName());

        favoriteRepository.findById(event.getFavoriteId()).ifPresentOrElse(
            favorite -> {
                favorite.setAlertsEnabled(true);
                favorite.setAlertId(event.getAlertId());
                favoriteRepository.save(favorite);
                log.info("[MS4] Favori {} mis a jour : alertsEnabled=true", favorite.getId());
            },
            () -> log.warn("[MS4] Favori {} introuvable (supprime entre-temps ?), evenement ignore",
                event.getFavoriteId())
        );
    }
}
