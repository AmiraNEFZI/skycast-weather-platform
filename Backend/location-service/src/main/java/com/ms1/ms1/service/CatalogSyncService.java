package com.ms1.ms1.service;

import com.ms1.ms1.dto.CityResponse;
import com.ms1.ms1.dto.GeocodingResultResponse;
import com.ms1.ms1.event.CityStoredEvent;
import com.ms1.ms1.model.City;
import com.ms1.ms1.model.Country;
import com.ms1.ms1.model.Timezone;
import com.ms1.ms1.repository.CityRepository;
import com.ms1.ms1.repository.CountryRepository;
import com.ms1.ms1.repository.TimezoneRepository;
import com.ms1.ms1.util.SlugUtils;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Searches the local PostgreSQL catalogue and, when nothing matches, imports places from Open-Meteo.
 *
 * <p>Imported places are matched on their Open-Meteo id (then on name + country), so searching the
 * same place again updates it instead of creating a duplicate. Every created/updated city gets a
 * stable {@code villeId} slug (e.g. {@code sfax}) used by MS2/MS3.</p>
 */
@Service
public class CatalogSyncService {

    /** How many Open-Meteo candidates are imported when the local catalogue has no match. */
    static final int RESULT_COUNT = 5;

    private final GeocodingService geocodingService;
    private final CityRepository cityRepository;
    private final CountryRepository countryRepository;
    private final TimezoneRepository timezoneRepository;
    private final ApplicationEventPublisher eventPublisher;

    public CatalogSyncService(GeocodingService geocodingService,
                              CityRepository cityRepository,
                              CountryRepository countryRepository,
                              TimezoneRepository timezoneRepository,
                              ApplicationEventPublisher eventPublisher) {
        this.geocodingService = geocodingService;
        this.cityRepository = cityRepository;
        this.countryRepository = countryRepository;
        this.timezoneRepository = timezoneRepository;
        this.eventPublisher = eventPublisher;
    }

    /**
     * Public search used by {@code GET /cities?name=}.
     * Returns local matches when they exist; otherwise imports candidates from Open-Meteo.
     */
    @Transactional
    public List<CityResponse> search(String name) {
        String term = name.trim();
        List<City> local = cityRepository.findTop20ByNameContainingIgnoreCaseOrderByNameAsc(term);
        if (!local.isEmpty()) {
            return local.stream().map(CityResponse::from).toList();
        }
        return importFromGeocoding(term, RESULT_COUNT);
    }

    /** Imports (upserts) Open-Meteo results into PostgreSQL and publishes a {@code CityStoredEvent} for each. */
    @Transactional
    public List<CityResponse> importFromGeocoding(String name, int count) {
        List<CityResponse> stored = new ArrayList<>();
        for (GeocodingResultResponse place : geocodingService.geocode(name, count)) {
            stored.add(CityResponse.from(upsert(place)));
        }
        return stored;
    }

    private City upsert(GeocodingResultResponse place) {
        Country country = findOrCreateCountry(place.countryCode(), place.country());
        Timezone timezone = findOrCreateTimezone(place.timezone());

        City city = cityRepository.findByOpenMeteoId(place.openMeteoId())
                .or(() -> cityRepository.findByCountryIdAndNameIgnoreCase(country.getId(), place.name()))
                .orElseGet(() -> new City(place.name(), place.latitude(), place.longitude(),
                        country, timezone, place.openMeteoId(), generateUniqueVilleId(place.name())));

        city.setName(place.name());
        city.setLatitude(place.latitude());
        city.setLongitude(place.longitude());
        city.setCountry(country);
        city.setTimezone(timezone);
        city.setOpenMeteoId(place.openMeteoId());

        City saved = cityRepository.save(city);
        eventPublisher.publishEvent(new CityStoredEvent(
                saved.getId(),
                String.valueOf(saved.getId()),
                saved.getName(),
                Instant.now(),
                saved.getOpenMeteoId(),
                country.getIsoCode(),
                timezone.getIanaName(),
                saved.getLatitude(),
                saved.getLongitude()));
        return saved;
    }

    private String generateUniqueVilleId(String name) {
        String base = SlugUtils.slugify(name);
        String candidate = base;
        int suffix = 2;
        while (cityRepository.existsByVilleId(candidate)) {
            candidate = base + "-" + suffix++;
        }
        return candidate;
    }

    private Country findOrCreateCountry(String countryCode, String countryName) {
        if (countryCode != null) {
            String iso = countryCode.toUpperCase(Locale.ROOT);
            return countryRepository.findByIsoCode(iso)
                    .orElseGet(() -> countryRepository.save(
                            new Country(countryName != null ? countryName : iso, iso)));
        }
        return countryRepository.findFirstByName(countryName)
                .orElseGet(() -> countryRepository.save(new Country(countryName, null)));
    }

    private Timezone findOrCreateTimezone(String ianaName) {
        return timezoneRepository.findByIanaName(ianaName)
                .orElseGet(() -> timezoneRepository.save(new Timezone(ianaName, ianaName)));
    }
}
