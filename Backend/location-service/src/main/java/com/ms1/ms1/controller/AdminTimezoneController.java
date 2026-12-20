package com.ms1.ms1.controller;

import com.ms1.ms1.dto.TimezoneRequest;
import com.ms1.ms1.dto.TimezoneResponse;
import com.ms1.ms1.service.TimezoneService;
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

/** Admin time zone catalogue (MS1 documentation, section 6). */
@RestController
@RequestMapping("/admin/timezones")
@PreAuthorize("hasRole('ADMIN')")
public class AdminTimezoneController {

    private final TimezoneService timezoneService;

    public AdminTimezoneController(TimezoneService timezoneService) {
        this.timezoneService = timezoneService;
    }

    @GetMapping
    public List<TimezoneResponse> list() {
        return timezoneService.findAll();
    }

    @GetMapping("/{timezoneId}")
    public TimezoneResponse get(@PathVariable Long timezoneId) {
        return timezoneService.getById(timezoneId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TimezoneResponse create(@Valid @RequestBody TimezoneRequest request) {
        return timezoneService.create(request);
    }

    @PutMapping("/{timezoneId}")
    public TimezoneResponse update(@PathVariable Long timezoneId,
                                   @Valid @RequestBody TimezoneRequest request) {
        return timezoneService.update(timezoneId, request);
    }

    /** Deletes a time zone only when no city references it. */
    @DeleteMapping("/{timezoneId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long timezoneId) {
        timezoneService.delete(timezoneId);
    }
}
