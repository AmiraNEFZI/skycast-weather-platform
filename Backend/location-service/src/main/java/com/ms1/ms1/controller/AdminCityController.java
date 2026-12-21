package com.ms1.ms1.controller;

import com.ms1.ms1.dto.CityRequest;
import com.ms1.ms1.dto.CityResponse;
import com.ms1.ms1.dto.CityValidationRequest;
import com.ms1.ms1.dto.DuplicateDetectionRequest;
import com.ms1.ms1.dto.DuplicateGroup;
import com.ms1.ms1.dto.PageResponse;
import com.ms1.ms1.dto.ValidationResult;
import com.ms1.ms1.service.CityService;
import com.ms1.ms1.service.CityValidationService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Admin city endpoints (MS1 documentation, section 6).
 * Access control is enforced by the platform's authentication layer (Gateway/Keycloak), not here.
 */
@RestController
@RequestMapping("/admin/cities")
@PreAuthorize("hasRole('ADMIN')")
public class AdminCityController {

    private final CityService cityService;
    private final CityValidationService validationService;

    public AdminCityController(CityService cityService, CityValidationService validationService) {
        this.cityService = cityService;
        this.validationService = validationService;
    }

    /** Lists the catalogue, optionally filtered by name. Example: {@code /admin/cities?name=tun&page=0&size=20}. */
    @GetMapping
    public PageResponse<CityResponse> list(
            @RequestParam(required = false) String name,
            @PageableDefault(size = 20, sort = "name") Pageable pageable) {
        return cityService.list(name, pageable);
    }

    @GetMapping("/{cityId}")
    public CityResponse get(@PathVariable Long cityId) {
        return cityService.getById(cityId);
    }

    /** Creates a city after validation; a unique villeId slug is generated when omitted. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CityResponse create(@Valid @RequestBody CityRequest request) {
        return cityService.create(request);
    }

    /** Updates a city; the existing villeId is kept stable. */
    @PutMapping("/{cityId}")
    public CityResponse update(@PathVariable Long cityId, @Valid @RequestBody CityRequest request) {
        return cityService.update(cityId, request);
    }

    /** Deletes a city, publishes {@code location.deleted}, and returns 204. */
    @DeleteMapping("/{cityId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long cityId) {
        cityService.delete(cityId);
    }

    /** Validates a set of geographic records before they are inserted. */
    @PostMapping("/validate")
    public List<ValidationResult> validate(@RequestBody List<CityValidationRequest> requests) {
        return validationService.validate(requests);
    }

    /** Detects potential duplicates (same name/country, same Open-Meteo id, or same name within 1 km). */
    @PostMapping("/detect-duplicates")
    public List<DuplicateGroup> detectDuplicates(
            @RequestBody(required = false) DuplicateDetectionRequest request) {
        return validationService.detectDuplicates(request);
    }
}
