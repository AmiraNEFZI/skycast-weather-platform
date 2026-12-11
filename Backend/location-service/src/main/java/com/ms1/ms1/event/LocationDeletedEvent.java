package com.ms1.ms1.event;

/**
 * Published when an admin deletes a city. MS4 uses the id to remove favorites
 * and clear defaultLocationId. Sent as JSON with routing key {@code location.deleted}.
 */
public record LocationDeletedEvent(Long cityId) {
}
