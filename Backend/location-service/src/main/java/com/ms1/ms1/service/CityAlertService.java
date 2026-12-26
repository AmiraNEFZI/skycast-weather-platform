package com.ms1.ms1.service;

import com.ms1.ms1.dto.CityAlertResponse;
import com.ms1.ms1.event.AlertCancelledEvent;
import com.ms1.ms1.event.AlertIssuedEvent;
import com.ms1.ms1.exception.CityNotFoundException;
import com.ms1.ms1.model.AlertStatus;
import com.ms1.ms1.model.City;
import com.ms1.ms1.model.CityAlert;
import com.ms1.ms1.repository.CityAlertRepository;
import com.ms1.ms1.repository.CityRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * Maintains MS1's read model of city alerts from MS5's asynchronous events.
 *
 * <p>Events are keyed by MS5's {@code alertId} (upsert) and ordered by {@code occurredAt}
 * (a stale event never overwrites newer state), so redelivery and out-of-order replay are
 * idempotent. Invalid events raise an exception, which the listener container rejects without
 * requeueing (team contract A3 rule 6).</p>
 */
@Service
public class CityAlertService {

    private static final Logger log = LoggerFactory.getLogger(CityAlertService.class);

    private final CityAlertRepository alertRepository;
    private final CityRepository cityRepository;

    public CityAlertService(CityAlertRepository alertRepository, CityRepository cityRepository) {
        this.alertRepository = alertRepository;
        this.cityRepository = cityRepository;
    }

    /** Handles {@code alert.issued}: creates or refreshes an active alert for a city. */
    @Transactional
    public void onAlertIssued(AlertIssuedEvent event) {
        if (event == null) {
            throw new IllegalArgumentException("Alert issued event is required");
        }
        Long alertId = requireAlertId(event.alertId());
        Instant occurredAt = requireOccurredAt(event.occurredAt());
        String alertType = requireText(event.alertType(), "alertType");
        String severity = requireText(event.severity(), "severity");
        String title = optionalText(event.title());
        String message = optionalText(event.message());
        City city = resolveCity(event.cityId(), event.villeId());

        CityAlert existing = alertRepository.findById(alertId).orElse(null);
        if (existing != null) {
            ensureSameCity(existing, city);
            if (occurredAt.isBefore(existing.getOccurredAt())) {
                log.info("Ignoring stale alert.issued for alertId={} (event occurredAt={} < stored={})",
                        alertId, occurredAt, existing.getOccurredAt());
                return;
            }
            existing.applyIssue(alertType, severity, title, message, occurredAt);
            alertRepository.save(existing);
            log.info("MS5 alert refreshed: alertId={}, cityId={}, type={}, severity={}, status={}",
                    alertId, existing.getCityId(), alertType, severity, existing.getStatus());
            return;
        }

        CityAlert alert = new CityAlert(alertId, city.getId(), alertType, severity,
                title, message, AlertStatus.ACTIVE, null, occurredAt);
        alertRepository.save(alert);
        log.info("MS5 alert stored: alertId={}, cityId={}, type={}, severity={}, occurredAt={}",
                alertId, city.getId(), alertType, severity, occurredAt);
    }

    /**
     * Handles {@code alert.cancelled}: marks the alert as cancelled. If the alert was never
     * seen (for example MS1 started after the issue), a cancelled tombstone is stored so a
     * late, older {@code alert.issued} replay cannot reactivate it.
     */
    @Transactional
    public void onAlertCancelled(AlertCancelledEvent event) {
        if (event == null) {
            throw new IllegalArgumentException("Alert cancelled event is required");
        }
        Long alertId = requireAlertId(event.alertId());
        Instant occurredAt = requireOccurredAt(event.occurredAt());
        String reason = optionalText(event.reason());
        City city = resolveCity(event.cityId(), event.villeId());

        CityAlert existing = alertRepository.findById(alertId).orElse(null);
        if (existing != null) {
            ensureSameCity(existing, city);
            if (occurredAt.isBefore(existing.getOccurredAt())) {
                log.info("Ignoring stale alert.cancelled for alertId={} (event occurredAt={} < stored={})",
                        alertId, occurredAt, existing.getOccurredAt());
                return;
            }
            existing.applyCancellation(reason, occurredAt);
            alertRepository.save(existing);
            log.info("MS5 alert cancelled: alertId={}, cityId={}, reason={}",
                    alertId, existing.getCityId(), reason);
            return;
        }

        CityAlert cancelled = new CityAlert(alertId, city.getId(), null, null, null, null,
                AlertStatus.CANCELLED, reason, occurredAt);
        alertRepository.save(cancelled);
        log.info("MS5 alert cancellation stored before issue: alertId={}, cityId={}, reason={}",
                alertId, city.getId(), reason);
    }

    /** Active alerts for a city, most recent first; 404 (CityNotFoundException) if unknown. */
    @Transactional(readOnly = true)
    public List<CityAlertResponse> activeForCity(Long cityId) {
        if (cityId == null) {
            throw new IllegalArgumentException("cityId is required");
        }
        City city = cityRepository.findById(cityId)
                .orElseThrow(() -> new CityNotFoundException(cityId));
        return alertRepository
                .findByCityIdAndStatusOrderByOccurredAtDesc(city.getId(), AlertStatus.ACTIVE)
                .stream()
                .map(alert -> CityAlertResponse.from(alert, city.getName()))
                .toList();
    }

    /**
     * Contract identifier is the numeric MS1 city id: {@code cityId} (Long) and/or the same
     * value as text in {@code villeId}. A numeric {@code villeId} alone is accepted, as is
     * MS1's legacy slug as a fallback for senders that only have the old REST field.
     */
    private City resolveCity(Long cityId, String villeId) {
        String rawVilleId = villeId == null ? "" : villeId.trim();
        Long numericVilleId = parseNumeric(rawVilleId);

        if (cityId != null) {
            if (numericVilleId != null && !numericVilleId.equals(cityId)) {
                throw new IllegalArgumentException(
                        "Alert event cityId=" + cityId + " and villeId='" + villeId + "' disagree");
            }
            return cityRepository.findById(cityId)
                    .orElseThrow(() -> new CityNotFoundException(cityId));
        }
        if (numericVilleId != null) {
            return cityRepository.findById(numericVilleId)
                    .orElseThrow(() -> new CityNotFoundException(numericVilleId));
        }
        if (!rawVilleId.isEmpty()) {
            return cityRepository.findByVilleId(rawVilleId)
                    .orElseThrow(() -> new CityNotFoundException(rawVilleId));
        }
        throw new IllegalArgumentException("Alert event must include cityId or villeId");
    }

    private static void ensureSameCity(CityAlert existing, City city) {
        if (!existing.getCityId().equals(city.getId())) {
            throw new IllegalArgumentException("Alert " + existing.getAlertId()
                    + " belongs to city " + existing.getCityId() + ", not " + city.getId());
        }
    }

    private static Long parseNumeric(String value) {
        if (value.isEmpty()) {
            return null;
        }
        try {
            return Long.valueOf(value);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static Long requireAlertId(Long alertId) {
        if (alertId == null) {
            throw new IllegalArgumentException("Alert event alertId is required");
        }
        return alertId;
    }

    private static Instant requireOccurredAt(Instant occurredAt) {
        if (occurredAt == null) {
            throw new IllegalArgumentException("Alert event occurredAt is required");
        }
        return occurredAt;
    }

    private static String requireText(String value, String field) {
        String trimmed = optionalText(value);
        if (trimmed == null) {
            throw new IllegalArgumentException("Alert event " + field + " is required");
        }
        return trimmed;
    }

    private static String optionalText(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
