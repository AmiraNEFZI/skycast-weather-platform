package com.ms1.ms1.service;

import com.ms1.ms1.dto.CityRequest;
import com.ms1.ms1.dto.CityResponse;
import com.ms1.ms1.dto.NearbyCityResponse;
import com.ms1.ms1.dto.PageResponse;
import com.ms1.ms1.event.CityStoredEvent;
import com.ms1.ms1.event.LocationDeletedEvent;
import com.ms1.ms1.exception.CityNotFoundException;
import com.ms1.ms1.exception.CountryNotFoundException;
import com.ms1.ms1.exception.DuplicateResourceException;
import com.ms1.ms1.exception.TimezoneNotFoundException;
import com.ms1.ms1.model.City;
import com.ms1.ms1.model.Country;
import com.ms1.ms1.model.Timezone;
import com.ms1.ms1.repository.CityRepository;
import com.ms1.ms1.repository.CountryRepository;
import com.ms1.ms1.repository.TimezoneRepository;
import com.ms1.ms1.util.GeoUtils;
import com.ms1.ms1.util.SlugUtils;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;

@Service
public class CityService {

    private final CityRepository cityRepository;
    private final CountryRepository countryRepository;
    private final TimezoneRepository timezoneRepository;
    private final ApplicationEventPublisher eventPublisher;

    public CityService(CityRepository cityRepository,
                       CountryRepository countryRepository,
                       TimezoneRepository timezoneRepository,
                       ApplicationEventPublisher eventPublisher) {
        this.cityRepository = cityRepository;
        this.countryRepository = countryRepository;
        this.timezoneRepository = timezoneRepository;
        this.eventPublisher = eventPublisher;
    }

    @Transactional(readOnly = true)
    public CityResponse getById(Long cityId) {
        return cityRepository.findById(cityId)
                .map(CityResponse::from)
                .orElseThrow(() -> new CityNotFoundException(cityId));
    }

    /** Lookup by the String identifier used by MS2/MS3 (e.g. {@code /locations/sfax}). */
    @Transactional(readOnly = true)
    public CityResponse getByVilleId(String villeId) {
        return cityRepository.findByVilleId(villeId)
                .map(CityResponse::from)
                .orElseThrow(() -> new CityNotFoundException(villeId));
    }

    /** Admin catalogue listing, optionally filtered by name and paginated. */
    @Transactional(readOnly = true)
    public PageResponse<CityResponse> list(String name, Pageable pageable) {
        Page<City> page = (name == null || name.isBlank())
                ? cityRepository.findAll(pageable)
                : cityRepository.findByNameContainingIgnoreCase(name.trim(), pageable);
        return PageResponse.from(page.map(CityResponse::from));
    }

    /** Admin: creates a city after validating its country, time zone and uniqueness. */
    @Transactional
    public CityResponse create(CityRequest request) {
        Country country = requireCountry(request.countryId());
        Timezone timezone = requireTimezone(request.timezoneId());

        String name = request.name().trim();
        ensureNameIsFree(country.getId(), name, null);

        String villeId = resolveVilleId(request.villeId(), name);
        if (cityRepository.existsByVilleId(villeId)) {
            throw new DuplicateResourceException("A city with villeId '" + villeId + "' already exists");
        }

        City city = new City(name, request.latitude(), request.longitude(),
                country, timezone, request.openMeteoId(), villeId);
        City saved = cityRepository.save(city);
        publishStored(saved);
        return CityResponse.from(saved);
    }

    /**
     * Admin: updates a city. The {@code villeId} is intentionally kept stable so consumers
     * (MS2/MS3) never lose the reference to an existing city.
     */
    @Transactional
    public CityResponse update(Long cityId, CityRequest request) {
        City city = cityRepository.findById(cityId)
                .orElseThrow(() -> new CityNotFoundException(cityId));
        Country country = requireCountry(request.countryId());
        Timezone timezone = requireTimezone(request.timezoneId());

        String name = request.name().trim();
        ensureNameIsFree(country.getId(), name, cityId);

        city.setName(name);
        city.setLatitude(request.latitude());
        city.setLongitude(request.longitude());
        city.setCountry(country);
        city.setTimezone(timezone);
        if (request.openMeteoId() != null) {
            city.setOpenMeteoId(request.openMeteoId());
        }

        City saved = cityRepository.save(city);
        publishStored(saved);
        return CityResponse.from(saved);
    }

    /**
     * Admin: deletes a city and publishes {@code LocationDeleted} after the commit,
     * so MS4 can remove the favorites that reference it and MS2/MS3 can update their data.
     *
     * <p>The event is built BEFORE the delete: once the row is gone, the name and villeId are lost.</p>
     */
    @Transactional
    public void delete(Long cityId) {
        City city = cityRepository.findById(cityId)
                .orElseThrow(() -> new CityNotFoundException(cityId));

        String villeId = city.getVilleId() != null ? city.getVilleId() : String.valueOf(city.getId());
        LocationDeletedEvent event = new LocationDeletedEvent(
                city.getId(), villeId, city.getName(), Instant.now());

        cityRepository.delete(city);
        eventPublisher.publishEvent(event);
    }

    /**
     * Stored cities within {@code radiusKm} of the given point, closest first.
     * Distances are computed in Java over the whole catalogue: fine for a catalogue of this size,
     * but a bounding-box filter in SQL would be the next optimisation if it grows.
     */
    @Transactional(readOnly = true)
    public List<NearbyCityResponse> findNearby(double latitude, double longitude, double radiusKm) {
        return cityRepository.findAll().stream()
                .map(city -> {
                    double distance = GeoUtils.distanceKm(latitude, longitude,
                            city.getLatitude().doubleValue(), city.getLongitude().doubleValue());
                    return new NearbyCityResponse(CityResponse.from(city), roundTwoDecimals(distance));
                })
                .filter(nearby -> nearby.distanceKm() <= radiusKm)
                .sorted(Comparator.comparingDouble(NearbyCityResponse::distanceKm))
                .toList();
    }

    private Country requireCountry(Long countryId) {
        return countryRepository.findById(countryId)
                .orElseThrow(() -> new CountryNotFoundException(countryId));
    }

    private Timezone requireTimezone(Long timezoneId) {
        return timezoneRepository.findById(timezoneId)
                .orElseThrow(() -> new TimezoneNotFoundException(timezoneId));
    }

    private void ensureNameIsFree(Long countryId, String name, Long excludedCityId) {
        cityRepository.findByCountryIdAndNameIgnoreCase(countryId, name)
                .filter(existing -> excludedCityId == null || !existing.getId().equals(excludedCityId))
                .ifPresent(existing -> {
                    throw new DuplicateResourceException(
                            "A city named '" + name + "' already exists in this country (id=" + existing.getId() + ")");
                });
    }

    private String resolveVilleId(String requestedVilleId, String name) {
        if (requestedVilleId != null && !requestedVilleId.isBlank()) {
            return SlugUtils.slugify(requestedVilleId);
        }
        String base = SlugUtils.slugify(name);
        String candidate = base;
        int suffix = 2;
        while (cityRepository.existsByVilleId(candidate)) {
            candidate = base + "-" + suffix++;
        }
        return candidate;
    }

    private void publishStored(City city) {
        eventPublisher.publishEvent(new CityStoredEvent(
                city.getId(),
                city.getVilleId(),
                city.getOpenMeteoId(),
                city.getName(),
                city.getCountry().getIsoCode(),
                city.getTimezone().getIanaName(),
                city.getLatitude(),
                city.getLongitude()));
    }

    private static double roundTwoDecimals(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
