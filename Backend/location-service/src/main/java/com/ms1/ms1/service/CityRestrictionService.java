package com.ms1.ms1.service;

import com.ms1.ms1.dto.CityRestrictionResponse;
import com.ms1.ms1.event.RestrictionDeletedEvent;
import com.ms1.ms1.event.RestrictionPublishedEvent;
import com.ms1.ms1.exception.CityNotFoundException;
import com.ms1.ms1.model.City;
import com.ms1.ms1.model.CityRestriction;
import com.ms1.ms1.repository.CityRepository;
import com.ms1.ms1.repository.CityRestrictionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Maintains MS1's read model of irrigation restrictions from MS2's asynchronous RabbitMQ events.
 *
 * <p>Events are keyed by MS2's {@code restrictionId} and ordered by {@code occurredAt}: a stale
 * event never overwrites newer state, and redelivery is idempotent. Deletions are stored as
 * tombstones so a late creation/update replay cannot resurrect a removed restriction. Invalid
 * events raise an exception, which the listener container rejects without requeueing
 * ({@code default-requeue-rejected=false}).</p>
 */
@Service
public class CityRestrictionService {

    private static final Logger log = LoggerFactory.getLogger(CityRestrictionService.class);
    private static final int MAX_MOTIF_LENGTH = 200;

    private final CityRestrictionRepository restrictionRepository;
    private final CityRepository cityRepository;

    public CityRestrictionService(CityRestrictionRepository restrictionRepository,
                                  CityRepository cityRepository) {
        this.restrictionRepository = restrictionRepository;
        this.cityRepository = cityRepository;
    }

    /**
     * Handles {@code irrigation.restriction.published} and {@code irrigation.restriction.updated}:
     * creates or refreshes the restriction projection.
     */
    @Transactional
    public void onRestrictionPublished(RestrictionPublishedEvent event) {
        if (event == null) {
            throw new IllegalArgumentException("Restriction event is required");
        }
        Long restrictionId = requireRestrictionId(event.restrictionId());
        Instant occurredAt = requireOccurredAt(event.occurredAt());
        LocalDate dateDebut = requireDate(event.dateDebut(), "dateDebut");
        LocalDate dateFin = requireDate(event.dateFin(), "dateFin");
        if (dateFin.isBefore(dateDebut)) {
            throw new IllegalArgumentException(
                    "Restriction dateFin must be on or after dateDebut");
        }
        String motif = requireMotif(event.motif());
        City city = resolveCity(event.villeId());

        CityRestriction existing = restrictionRepository.findById(restrictionId).orElse(null);
        if (existing != null) {
            ensureSameCity(existing, city);
            if (occurredAt.isBefore(existing.getOccurredAt())) {
                log.info("Ignoring stale restriction event for restrictionId={} "
                                + "(event occurredAt={} < stored={})",
                        restrictionId, occurredAt, existing.getOccurredAt());
                return;
            }
            existing.applyDetails(dateDebut, dateFin, motif, occurredAt);
            restrictionRepository.save(existing);
            log.info("MS2 restriction refreshed: restrictionId={}, cityId={}, dates={}..{}",
                    restrictionId, existing.getCityId(), dateDebut, dateFin);
            return;
        }

        CityRestriction restriction = new CityRestriction(restrictionId, city.getId(),
                dateDebut, dateFin, motif, false, occurredAt);
        restrictionRepository.save(restriction);
        log.info("MS2 restriction stored: restrictionId={}, cityId={}, dates={}..{}",
                restrictionId, city.getId(), dateDebut, dateFin);
    }

    /**
     * Handles {@code irrigation.restriction.deleted}: marks the restriction as deleted. If it was
     * never seen (for example MS1 started after creation), a tombstone is stored so a late
     * creation replay cannot resurrect it.
     */
    @Transactional
    public void onRestrictionDeleted(RestrictionDeletedEvent event) {
        if (event == null) {
            throw new IllegalArgumentException("Restriction deleted event is required");
        }
        Long restrictionId = requireRestrictionId(event.restrictionId());
        Instant occurredAt = requireOccurredAt(event.occurredAt());
        String rawVilleId = event.villeId() == null ? "" : event.villeId().trim();

        CityRestriction existing = restrictionRepository.findById(restrictionId).orElse(null);
        if (existing != null) {
            if (!rawVilleId.isEmpty()) {
                ensureSameCity(existing, resolveCity(rawVilleId));
            }
            if (occurredAt.isBefore(existing.getOccurredAt())) {
                log.info("Ignoring stale restriction deletion for restrictionId={} "
                                + "(event occurredAt={} < stored={})",
                        restrictionId, occurredAt, existing.getOccurredAt());
                return;
            }
            existing.applyDeletion(occurredAt);
            restrictionRepository.save(existing);
            log.info("MS2 restriction deleted: restrictionId={}, cityId={}",
                    restrictionId, existing.getCityId());
            return;
        }

        if (rawVilleId.isEmpty()) {
            throw new IllegalArgumentException(
                    "Restriction deleted event villeId is required for an unknown restriction");
        }
        City city = resolveCity(rawVilleId);
        CityRestriction tombstone = new CityRestriction(restrictionId, city.getId(),
                null, null, null, true, occurredAt);
        restrictionRepository.save(tombstone);
        log.info("MS2 restriction deletion stored before creation: restrictionId={}, cityId={}",
                restrictionId, city.getId());
    }

    /** Non-deleted restrictions for a city, status computed from dates; 404 if unknown city. */
    @Transactional(readOnly = true)
    public List<CityRestrictionResponse> forCity(Long cityId) {
        if (cityId == null) {
            throw new IllegalArgumentException("cityId is required");
        }
        City city = cityRepository.findById(cityId)
                .orElseThrow(() -> new CityNotFoundException(cityId));
        LocalDate today = LocalDate.now();
        return restrictionRepository.findByCityIdAndDeletedFalseOrderByDateDebutAsc(city.getId())
                .stream()
                .map(restriction -> CityRestrictionResponse.from(restriction, city.getName(), today))
                .toList();
    }

    /** All non-deleted restrictions known to MS1, for the global synchronized read view. */
    @Transactional(readOnly = true)
    public List<CityRestrictionResponse> listAll() {
        List<CityRestriction> restrictions =
                restrictionRepository.findByDeletedFalseOrderByCityIdAscDateDebutAsc();
        if (restrictions.isEmpty()) {
            return List.of();
        }
        List<Long> cityIds = restrictions.stream()
                .map(CityRestriction::getCityId)
                .distinct()
                .toList();
        Map<Long, City> cities = cityRepository.findAllById(cityIds).stream()
                .collect(Collectors.toMap(City::getId, Function.identity()));
        LocalDate today = LocalDate.now();
        return restrictions.stream()
                .map(restriction -> {
                    City city = cities.get(restriction.getCityId());
                    String cityName = city == null ? String.valueOf(restriction.getCityId()) : city.getName();
                    return CityRestrictionResponse.from(restriction, cityName, today);
                })
                .toList();
    }

    private City resolveCity(String villeId) {
        String raw = villeId == null ? "" : villeId.trim();
        if (raw.isEmpty()) {
            throw new IllegalArgumentException("Restriction event villeId is required");
        }
        Long numeric = parseNumeric(raw);
        if (numeric != null) {
            return cityRepository.findById(numeric)
                    .orElseThrow(() -> new CityNotFoundException(numeric));
        }
        return cityRepository.findByVilleId(raw)
                .orElseThrow(() -> new CityNotFoundException(raw));
    }

    private static void ensureSameCity(CityRestriction existing, City city) {
        if (!existing.getCityId().equals(city.getId())) {
            throw new IllegalArgumentException("Restriction " + existing.getRestrictionId()
                    + " belongs to city " + existing.getCityId() + ", not " + city.getId());
        }
    }

    private static Long parseNumeric(String value) {
        try {
            return Long.valueOf(value);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static Long requireRestrictionId(Long restrictionId) {
        if (restrictionId == null) {
            throw new IllegalArgumentException("Restriction event restrictionId is required");
        }
        return restrictionId;
    }

    private static Instant requireOccurredAt(Instant occurredAt) {
        if (occurredAt == null) {
            throw new IllegalArgumentException("Restriction event occurredAt is required");
        }
        return occurredAt;
    }

    private static LocalDate requireDate(LocalDate date, String field) {
        if (date == null) {
            throw new IllegalArgumentException("Restriction event " + field + " is required");
        }
        return date;
    }

    private static String requireMotif(String motif) {
        if (motif == null || motif.trim().isEmpty()) {
            throw new IllegalArgumentException("Restriction event motif is required");
        }
        String trimmed = motif.trim();
        if (trimmed.length() > MAX_MOTIF_LENGTH) {
            throw new IllegalArgumentException("Restriction event motif exceeds 200 characters");
        }
        return trimmed;
    }
}
