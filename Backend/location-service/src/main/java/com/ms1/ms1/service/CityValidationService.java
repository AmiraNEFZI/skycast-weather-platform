package com.ms1.ms1.service;

import com.ms1.ms1.dto.CityResponse;
import com.ms1.ms1.dto.CityValidationRequest;
import com.ms1.ms1.dto.DuplicateDetectionRequest;
import com.ms1.ms1.dto.DuplicateGroup;
import com.ms1.ms1.dto.ValidationResult;
import com.ms1.ms1.model.City;
import com.ms1.ms1.repository.CityRepository;
import com.ms1.ms1.repository.CountryRepository;
import com.ms1.ms1.repository.TimezoneRepository;
import com.ms1.ms1.util.GeoUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Admin helpers from the MS1 documentation:
 * {@code POST /admin/cities/validate} and {@code POST /admin/cities/detect-duplicates}.
 */
@Service
public class CityValidationService {

    private static final BigDecimal MIN_LATITUDE = BigDecimal.valueOf(-90);
    private static final BigDecimal MAX_LATITUDE = BigDecimal.valueOf(90);
    private static final BigDecimal MIN_LONGITUDE = BigDecimal.valueOf(-180);
    private static final BigDecimal MAX_LONGITUDE = BigDecimal.valueOf(180);
    private static final double DUPLICATE_DISTANCE_KM = 1.0;
    private static final double FILTER_DISTANCE_KM = 50.0;

    private final CityRepository cityRepository;
    private final CountryRepository countryRepository;
    private final TimezoneRepository timezoneRepository;

    public CityValidationService(CityRepository cityRepository,
                                 CountryRepository countryRepository,
                                 TimezoneRepository timezoneRepository) {
        this.cityRepository = cityRepository;
        this.countryRepository = countryRepository;
        this.timezoneRepository = timezoneRepository;
    }

    /** Validates every candidate independently and returns one result per candidate. */
    @Transactional(readOnly = true)
    public List<ValidationResult> validate(List<CityValidationRequest> requests) {
        if (requests == null || requests.isEmpty()) {
            return List.of();
        }
        List<ValidationResult> results = new ArrayList<>();
        for (int index = 0; index < requests.size(); index++) {
            results.add(validateOne(index, requests.get(index)));
        }
        return results;
    }

    private ValidationResult validateOne(int index, CityValidationRequest request) {
        List<String> errors = new ArrayList<>();

        if (request == null) {
            return new ValidationResult(index, false, List.of("candidate is null"));
        }

        String name = request.name() == null ? null : request.name().trim();
        if (name == null || name.isBlank()) {
            errors.add("name is required");
        } else if (name.length() > 150) {
            errors.add("name must be at most 150 characters");
        }

        validateCoordinates(request.latitude(), request.longitude(), errors);

        boolean countryExists = false;
        if (request.countryId() == null) {
            errors.add("countryId is required");
        } else {
            countryExists = countryRepository.existsById(request.countryId());
            if (!countryExists) {
                errors.add("country not found: " + request.countryId());
            }
        }

        if (request.timezoneId() == null) {
            errors.add("timezoneId is required");
        } else if (!timezoneRepository.existsById(request.timezoneId())) {
            errors.add("time zone not found: " + request.timezoneId());
        }

        if (request.villeId() != null && !request.villeId().isBlank()) {
            String villeId = request.villeId().trim();
            if (!villeId.matches("^[a-z0-9]+(?:-[a-z0-9]+)*$")) {
                errors.add("villeId must be a lowercase slug such as 'sfax' or 'la-marsa'");
            } else if (cityRepository.existsByVilleId(villeId)) {
                errors.add("villeId already exists: " + villeId);
            }
        }

        if (countryExists && name != null && !name.isBlank()) {
            cityRepository.findByCountryIdAndNameIgnoreCase(request.countryId(), name)
                    .ifPresent(existing -> errors.add(
                            "a city with the same name already exists in this country (id=" + existing.getId() + ")"));
        }

        return new ValidationResult(index, errors.isEmpty(), List.copyOf(errors));
    }

    private static void validateCoordinates(BigDecimal latitude, BigDecimal longitude, List<String> errors) {
        if (latitude == null) {
            errors.add("latitude is required");
        } else if (latitude.compareTo(MIN_LATITUDE) < 0 || latitude.compareTo(MAX_LATITUDE) > 0) {
            errors.add("latitude must be between -90 and 90");
        }

        if (longitude == null) {
            errors.add("longitude is required");
        } else if (longitude.compareTo(MIN_LONGITUDE) < 0 || longitude.compareTo(MAX_LONGITUDE) > 0) {
            errors.add("longitude must be between -180 and 180");
        }
    }

    /**
     * Finds potential duplicates in the catalogue. Optional filters narrow the scan:
     * {@code name} (contains), {@code countryId}, {@code openMeteoId}, or a point
     * ({@code latitude}+{@code longitude}) within 50 km.
     */
    @Transactional(readOnly = true)
    public List<DuplicateGroup> detectDuplicates(DuplicateDetectionRequest filter) {
        List<City> cities = cityRepository.findAll();
        List<City> candidates = applyFilter(cities, filter);

        List<DuplicateGroup> groups = new ArrayList<>();
        Set<String> seenGroups = new LinkedHashSet<>();

        // 1) Same name in the same country.
        Map<String, List<City>> byNameAndCountry = candidates.stream()
                .collect(Collectors.groupingBy(
                        city -> normalizedName(city.getName()) + "|" + city.getCountry().getId(),
                        LinkedHashMap::new, Collectors.toList()));
        byNameAndCountry.values().stream()
                .filter(group -> group.size() > 1)
                .forEach(group -> addGroup(groups, seenGroups, "same name in the same country", group));

        // 2) Same Open-Meteo external id.
        Map<Long, List<City>> byOpenMeteoId = candidates.stream()
                .filter(city -> city.getOpenMeteoId() != null)
                .collect(Collectors.groupingBy(City::getOpenMeteoId, LinkedHashMap::new, Collectors.toList()));
        byOpenMeteoId.values().stream()
                .filter(group -> group.size() > 1)
                .forEach(group -> addGroup(groups, seenGroups, "same Open-Meteo id", group));

        // 3) Same name within 1 km (typically the same place recorded under two countries).
        for (int i = 0; i < candidates.size(); i++) {
            for (int j = i + 1; j < candidates.size(); j++) {
                City left = candidates.get(i);
                City right = candidates.get(j);
                if (!normalizedName(left.getName()).equals(normalizedName(right.getName()))) {
                    continue;
                }
                double distance = GeoUtils.distanceKm(
                        left.getLatitude().doubleValue(), left.getLongitude().doubleValue(),
                        right.getLatitude().doubleValue(), right.getLongitude().doubleValue());
                if (distance <= DUPLICATE_DISTANCE_KM) {
                    addGroup(groups, seenGroups, "same name within 1 km", List.of(left, right));
                }
            }
        }

        return groups;
    }

    private static List<City> applyFilter(List<City> cities, DuplicateDetectionRequest filter) {
        if (filter == null) {
            return cities;
        }
        return cities.stream()
                .filter(city -> filter.name() == null || filter.name().isBlank()
                        || normalizedName(city.getName()).contains(normalizedName(filter.name())))
                .filter(city -> filter.countryId() == null
                        || city.getCountry().getId().equals(filter.countryId()))
                .filter(city -> filter.openMeteoId() == null
                        || filter.openMeteoId().equals(city.getOpenMeteoId()))
                .filter(city -> filter.latitude() == null || filter.longitude() == null
                        || GeoUtils.distanceKm(
                                filter.latitude().doubleValue(), filter.longitude().doubleValue(),
                                city.getLatitude().doubleValue(), city.getLongitude().doubleValue())
                        <= FILTER_DISTANCE_KM)
                .toList();
    }

    private static void addGroup(List<DuplicateGroup> groups, Set<String> seenGroups,
                                 String reason, List<City> cities) {
        String key = cities.stream()
                .map(City::getId)
                .sorted()
                .map(String::valueOf)
                .collect(Collectors.joining(","));
        if (!seenGroups.add(key)) {
            return;
        }
        List<CityResponse> responses = cities.stream()
                .sorted((left, right) -> Long.compare(left.getId(), right.getId()))
                .map(CityResponse::from)
                .toList();
        groups.add(new DuplicateGroup(reason, responses));
    }

    private static String normalizedName(String name) {
        return name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
    }
}
