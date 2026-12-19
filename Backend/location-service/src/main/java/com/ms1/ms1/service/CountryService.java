package com.ms1.ms1.service;

import com.ms1.ms1.dto.CountryRequest;
import com.ms1.ms1.dto.CountryResponse;
import com.ms1.ms1.exception.CountryNotFoundException;
import com.ms1.ms1.exception.DuplicateResourceException;
import com.ms1.ms1.exception.InvalidRequestException;
import com.ms1.ms1.exception.ResourceInUseException;
import com.ms1.ms1.model.Country;
import com.ms1.ms1.repository.CityRepository;
import com.ms1.ms1.repository.CountryRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
public class CountryService {

    private final CountryRepository countryRepository;
    private final CityRepository cityRepository;

    public CountryService(CountryRepository countryRepository, CityRepository cityRepository) {
        this.countryRepository = countryRepository;
        this.cityRepository = cityRepository;
    }

    @Transactional(readOnly = true)
    public List<CountryResponse> findAll() {
        return countryRepository.findAll(Sort.by("name")).stream()
                .map(CountryResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public CountryResponse getById(Long countryId) {
        return countryRepository.findById(countryId)
                .map(CountryResponse::from)
                .orElseThrow(() -> new CountryNotFoundException(countryId));
    }

    @Transactional
    public CountryResponse create(CountryRequest request) {
        String name = request.name().trim();
        String isoCode = normalizeIsoCode(request.isoCode());

        if (countryRepository.existsByNameIgnoreCase(name)) {
            throw new DuplicateResourceException("A country named '" + name + "' already exists");
        }
        if (isoCode != null && countryRepository.existsByIsoCode(isoCode)) {
            throw new DuplicateResourceException("A country with isoCode '" + isoCode + "' already exists");
        }

        return CountryResponse.from(countryRepository.save(new Country(name, isoCode)));
    }

    @Transactional
    public CountryResponse update(Long countryId, CountryRequest request) {
        Country country = countryRepository.findById(countryId)
                .orElseThrow(() -> new CountryNotFoundException(countryId));

        String name = request.name().trim();
        String isoCode = normalizeIsoCode(request.isoCode());

        if (countryRepository.existsByNameIgnoreCaseAndIdNot(name, countryId)) {
            throw new DuplicateResourceException("A country named '" + name + "' already exists");
        }
        if (isoCode != null && countryRepository.existsByIsoCodeAndIdNot(isoCode, countryId)) {
            throw new DuplicateResourceException("A country with isoCode '" + isoCode + "' already exists");
        }

        country.setName(name);
        country.setIsoCode(isoCode);
        return CountryResponse.from(countryRepository.save(country));
    }

    @Transactional
    public void delete(Long countryId) {
        Country country = countryRepository.findById(countryId)
                .orElseThrow(() -> new CountryNotFoundException(countryId));

        if (cityRepository.countByCountryId(countryId) > 0) {
            throw new ResourceInUseException(
                    "Country " + countryId + " cannot be deleted because at least one city references it");
        }
        countryRepository.delete(country);
    }

    private static String normalizeIsoCode(String isoCode) {
        if (isoCode == null || isoCode.isBlank()) {
            return null;
        }
        String normalized = isoCode.trim().toUpperCase(Locale.ROOT);
        if (normalized.length() != 2) {
            throw new InvalidRequestException("isoCode must contain exactly 2 letters");
        }
        return normalized;
    }
}
