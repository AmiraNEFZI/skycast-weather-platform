package com.ms1.ms1.controller;

import com.ms1.ms1.dto.CountryRequest;
import com.ms1.ms1.dto.CountryResponse;
import com.ms1.ms1.service.CountryService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Admin country catalogue (MS1 documentation, section 6). */
@RestController
@RequestMapping("/admin/countries")
@PreAuthorize("hasRole('ADMIN')")
public class AdminCountryController {

    private final CountryService countryService;

    public AdminCountryController(CountryService countryService) {
        this.countryService = countryService;
    }

    @GetMapping
    public List<CountryResponse> list() {
        return countryService.findAll();
    }

    @GetMapping("/{countryId}")
    public CountryResponse get(@PathVariable Long countryId) {
        return countryService.getById(countryId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CountryResponse create(@Valid @RequestBody CountryRequest request) {
        return countryService.create(request);
    }

    @PutMapping("/{countryId}")
    public CountryResponse update(@PathVariable Long countryId,
                                  @Valid @RequestBody CountryRequest request) {
        return countryService.update(countryId, request);
    }

    /** Deletes a country only when no city references it. */
    @DeleteMapping("/{countryId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long countryId) {
        countryService.delete(countryId);
    }
}
