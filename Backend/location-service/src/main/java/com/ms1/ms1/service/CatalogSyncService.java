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
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Searches Open-Meteo and stores the results in PostgreSQL.
 * Cities are matched on their Open-Meteo id, so searching the same place again updates it instead of duplicating it.
 */
@Service
public class CatalogSyncService {

    /** Every name search asks Open-Meteo for exactly one result. */
    static final int RESULT_COUNT = 1;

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

    @Transactional
    public List<CityResponse> searchAndStore(String name) {
        List<CityResponse> stored = new ArrayList<>();
        for (GeocodingResultResponse place : geocodingService.geocode(name, RESULT_COUNT)) {
            Country country = findOrCreateCountry(place.countryCode(), place.country());
            Timezone timezone = findOrCreateTimezone(place.timezone());

            City city = cityRepository.findByOpenMeteoId(place.openMeteoId())
                    .orElseGet(() -> new City(place.name(), place.latitude(), place.longitude(),
                            country, timezone, place.openMeteoId()));
            city.setName(place.name());
            city.setLatitude(place.latitude());
            city.setLongitude(place.longitude());
            city.setCountry(country);
            city.setTimezone(timezone);

            City saved = cityRepository.save(city);
            eventPublisher.publishEvent(new CityStoredEvent(
                    saved.getId(), saved.getOpenMeteoId(), saved.getName(),
                    country.getIsoCode(), timezone.getIanaName(),
                    saved.getLatitude(), saved.getLongitude()));
            stored.add(CityResponse.from(saved));
        }
        return stored;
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
