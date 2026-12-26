package com.skycast.favoritespreferences.producer;

import com.skycast.favoritespreferences.config.RabbitMQConfig;
import com.skycast.favoritespreferences.event.FavoriteAddedEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

/**
 * PRODUCER de MS4 : publie les evenements "favorite.added" dans RabbitMQ.
 * L'envoi est asynchrone : MS4 n'attend pas que MS5 traite le message.
 */
@Slf4j
@Service
public class FavoriteProducer {

    private final RabbitTemplate rabbitTemplate;

    public FavoriteProducer(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void publishFavoriteAdded(FavoriteAddedEvent event) {
        try {
            rabbitTemplate.convertAndSend(
                RabbitMQConfig.EXCHANGE,
                RabbitMQConfig.FAVORITE_ADDED_ROUTING_KEY,
                event);
            log.info("[MS4 -> RabbitMQ] favorite.added publie : favoriteId={}, ville={}",
                event.getFavoriteId(), event.getCityName());
        } catch (AmqpException e) {
            // Le favori est deja enregistre : une panne RabbitMQ ne doit pas faire echouer la requete
            log.error("[MS4] Echec de publication de favorite.added (RabbitMQ indisponible ?) : {}", e.getMessage());
        }
    }
}
