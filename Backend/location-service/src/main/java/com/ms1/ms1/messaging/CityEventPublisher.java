package com.ms1.ms1.messaging;

import com.ms1.ms1.event.CityStoredEvent;
import com.ms1.ms1.event.LocationDeletedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import static com.ms1.ms1.config.RabbitMQConfig.CITY_STORED_ROUTING_KEY;
import static com.ms1.ms1.config.RabbitMQConfig.LOCATION_DELETED_ROUTING_KEY;
import static com.ms1.ms1.config.RabbitMQConfig.LOCATION_EXCHANGE;

/**
 * Sends city events to RabbitMQ only after the database transaction has committed,
 * so consumers never receive an event for a change that was rolled back.
 */
@Component
public class CityEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(CityEventPublisher.class);

    private final RabbitTemplate rabbitTemplate;

    public CityEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onCityStored(CityStoredEvent event) {
        send(CITY_STORED_ROUTING_KEY, event, event.cityId());
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onLocationDeleted(LocationDeletedEvent event) {
        send(LOCATION_DELETED_ROUTING_KEY, event, event.cityId());
    }

    private void send(String routingKey, Object payload, Long cityId) {
        try {
            rabbitTemplate.convertAndSend(LOCATION_EXCHANGE, routingKey, payload);
        } catch (AmqpException e) {
            // The database change is already committed; a broker outage must not turn the request into an error.
            log.warn("Could not publish {} event for cityId={}", routingKey, cityId, e);
        }
    }
}
