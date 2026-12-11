package com.ms1.ms1.controller;

import com.ms1.ms1.dto.DeleteCityResponse;
import com.ms1.ms1.service.CityService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Admin city endpoints. Only delete is exposed; the rest of the admin CRUD is out of scope.
 * Access control is enforced by the platform's authentication layer, not in this service.
 */
@RestController
@RequestMapping("/admin/cities")
public class AdminCityController {

    private final CityService cityService;

    public AdminCityController(CityService cityService) {
        this.cityService = cityService;
    }

    /** Deletes a city, publishes LocationDeleted, and returns a confirmation. 404 if the city does not exist. */
    @DeleteMapping("/{cityId}")
    public DeleteCityResponse delete(@PathVariable Long cityId) {
        cityService.delete(cityId);
        return new DeleteCityResponse(cityId, "City " + cityId + " deleted successfully");
    }
}
