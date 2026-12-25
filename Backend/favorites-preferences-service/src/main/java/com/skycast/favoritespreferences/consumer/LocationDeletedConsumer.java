package com.skycast.favoritespreferences.consumer;

import com.skycast.favoritespreferences.config.RabbitMQConfig;
import com.skycast.favoritespreferences.event.LocationDeletedEvent;
import com.skycast.favoritespreferences.service.FavoriteService;
import com.skycast.favoritespreferences.service.UserPreferencesService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Service;

/**
 * CONSUMER de MS4 : recoit "location.deleted" publie par MS1.
 * Supprime les favoris de cette ville et vide la ville par defaut des preferences.
 * Idempotent : recevoir deux fois le meme message ne change rien la deuxieme fois.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LocationDeletedConsumer {

    private final FavoriteService favoriteService;
    private final UserPreferencesService userPreferencesService;

    @RabbitListener(queues = RabbitMQConfig.LOCATION_DELETED_QUEUE)
    public void onLocationDeleted(LocationDeletedEvent event) {
        if (event.cityId() == null) {
            log.warn("[RabbitMQ -> MS4] location.deleted sans cityId, evenement ignore : {}", event);
            return;
        }
        int favorites = favoriteService.removeFavoritesOfDeletedCity(event.cityId());
        int preferences = userPreferencesService.clearDeletedDefaultCity(event.cityId());
        log.info("[RabbitMQ -> MS4] location.deleted recu : cityId={}, ville={}, favoris supprimes={}, preferences videes={}",
            event.cityId(), event.cityName(), favorites, preferences);
    }
}
