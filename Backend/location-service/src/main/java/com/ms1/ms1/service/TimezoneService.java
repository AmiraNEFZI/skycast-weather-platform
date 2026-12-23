package com.ms1.ms1.service;

import com.ms1.ms1.dto.TimezoneRequest;
import com.ms1.ms1.dto.TimezoneResponse;
import com.ms1.ms1.exception.DuplicateResourceException;
import com.ms1.ms1.exception.InvalidRequestException;
import com.ms1.ms1.exception.ResourceInUseException;
import com.ms1.ms1.exception.TimezoneNotFoundException;
import com.ms1.ms1.model.Timezone;
import com.ms1.ms1.repository.CityRepository;
import com.ms1.ms1.repository.TimezoneRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.List;

@Service
public class TimezoneService {

    private final TimezoneRepository timezoneRepository;
    private final CityRepository cityRepository;

    public TimezoneService(TimezoneRepository timezoneRepository, CityRepository cityRepository) {
        this.timezoneRepository = timezoneRepository;
        this.cityRepository = cityRepository;
    }

    @Transactional(readOnly = true)
    public List<TimezoneResponse> findAll() {
        return timezoneRepository.findAll(Sort.by("ianaName")).stream()
                .map(TimezoneResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public TimezoneResponse getById(Long timezoneId) {
        return timezoneRepository.findById(timezoneId)
                .map(TimezoneResponse::from)
                .orElseThrow(() -> new TimezoneNotFoundException(timezoneId));
    }

    @Transactional
    public TimezoneResponse create(TimezoneRequest request) {
        String name = request.name().trim();
        String ianaName = normalizeIanaName(request.ianaName());

        if (timezoneRepository.existsByNameIgnoreCase(name)) {
            throw new DuplicateResourceException("A time zone named '" + name + "' already exists");
        }
        if (timezoneRepository.existsByIanaName(ianaName)) {
            throw new DuplicateResourceException("A time zone with IANA name '" + ianaName + "' already exists");
        }

        return TimezoneResponse.from(timezoneRepository.save(new Timezone(name, ianaName)));
    }

    @Transactional
    public TimezoneResponse update(Long timezoneId, TimezoneRequest request) {
        Timezone timezone = timezoneRepository.findById(timezoneId)
                .orElseThrow(() -> new TimezoneNotFoundException(timezoneId));

        String name = request.name().trim();
        String ianaName = normalizeIanaName(request.ianaName());

        if (timezoneRepository.existsByNameIgnoreCaseAndIdNot(name, timezoneId)) {
            throw new DuplicateResourceException("A time zone named '" + name + "' already exists");
        }
        if (timezoneRepository.existsByIanaNameAndIdNot(ianaName, timezoneId)) {
            throw new DuplicateResourceException("A time zone with IANA name '" + ianaName + "' already exists");
        }

        timezone.setName(name);
        timezone.setIanaName(ianaName);
        return TimezoneResponse.from(timezoneRepository.save(timezone));
    }

    @Transactional
    public void delete(Long timezoneId) {
        Timezone timezone = timezoneRepository.findById(timezoneId)
                .orElseThrow(() -> new TimezoneNotFoundException(timezoneId));

        if (cityRepository.countByTimezoneId(timezoneId) > 0) {
            throw new ResourceInUseException(
                    "Time zone " + timezoneId + " cannot be deleted because at least one city references it");
        }
        timezoneRepository.delete(timezone);
    }

    private static String normalizeIanaName(String ianaName) {
        String normalized = ianaName.trim();
        try {
            ZoneId.of(normalized);
        } catch (DateTimeException ex) {
            throw new InvalidRequestException(
                    "Invalid IANA time zone: '" + normalized + "'. Example: Europe/Paris");
        }
        return normalized;
    }
}
