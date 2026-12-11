package com.ms1.ms1.service;

import com.ms1.ms1.dto.CityResponse;
import com.ms1.ms1.dto.NearbyCityResponse;
import com.ms1.ms1.event.LocationDeletedEvent;
import com.ms1.ms1.exception.CityNotFoundException;
import com.ms1.ms1.repository.CityRepository;
import com.ms1.ms1.util.GeoUtils;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;

@Service
public class CityService {

    private final CityRepository cityRepository;
    private final ApplicationEventPublisher eventPublisher;

    public CityService(CityRepository cityRepository, ApplicationEventPublisher eventPublisher) {
        this.cityRepository = cityRepository;
        this.eventPublisher = eventPublisher;
    }

    @Transactional(readOnly = true)
    public CityResponse getById(Long cityId) {
        return cityRepository.findById(cityId)
                .map(CityResponse::from)
                .orElseThrow(() -> new CityNotFoundException(cityId));
    }

    /**
     * Admin: deletes a city and publishes {@code LocationDeleted} after the commit,
     * so MS4 can remove the favorites that reference it.
     */
    @Transactional
    public void delete(Long cityId) {
        var city = cityRepository.findById(cityId)
                .orElseThrow(() -> new CityNotFoundException(cityId));
        cityRepository.delete(city);
        eventPublisher.publishEvent(new LocationDeletedEvent(cityId));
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

    private static double roundTwoDecimals(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
