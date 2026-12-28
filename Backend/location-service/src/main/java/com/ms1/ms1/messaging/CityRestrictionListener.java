package com.ms1.ms1.messaging;

import com.ms1.ms1.event.RestrictionDeletedEvent;
import com.ms1.ms1.event.RestrictionPublishedEvent;
import com.ms1.ms1.service.CityRestrictionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import static com.ms1.ms1.config.RabbitMQConfig.LOCATION_RESTRICTIONS_DELETED_QUEUE;
import static com.ms1.ms1.config.RabbitMQConfig.LOCATION_RESTRICTIONS_PUBLISHED_QUEUE;
import static com.ms1.ms1.config.RabbitMQConfig.LOCATION_RESTRICTIONS_UPDATED_QUEUE;

/**
 * MS1 as consumer of MS2's irrigation restriction lifecycle events.
 *
 * <p>Each event type has its own durable MS1 queue bound to {@code skycast.events}. The JSON
 * converter deserializes with MS1's record type, ignoring foreign type headers and unknown
 * fields. Validation/business errors propagate so the container rejects the message without
 * requeueing ({@code default-requeue-rejected=false}); valid redeliveries are idempotent in
 * {@link CityRestrictionService}.</p>
 */
@Component
public class CityRestrictionListener {

    private static final Logger log = LoggerFactory.getLogger(CityRestrictionListener.class);

    private final CityRestrictionService cityRestrictionService;

    public CityRestrictionListener(CityRestrictionService cityRestrictionService) {
        this.cityRestrictionService = cityRestrictionService;
    }

    @RabbitListener(queues = LOCATION_RESTRICTIONS_PUBLISHED_QUEUE)
    public void onRestrictionPublished(RestrictionPublishedEvent event) {
        log.debug("MS2 irrigation.restriction.published received: {}", event);
        cityRestrictionService.onRestrictionPublished(event);
    }

    @RabbitListener(queues = LOCATION_RESTRICTIONS_UPDATED_QUEUE)
    public void onRestrictionUpdated(RestrictionPublishedEvent event) {
        log.debug("MS2 irrigation.restriction.updated received: {}", event);
        cityRestrictionService.onRestrictionPublished(event);
    }

    @RabbitListener(queues = LOCATION_RESTRICTIONS_DELETED_QUEUE)
    public void onRestrictionDeleted(RestrictionDeletedEvent event) {
        log.debug("MS2 irrigation.restriction.deleted received: {}", event);
        cityRestrictionService.onRestrictionDeleted(event);
    }
}
