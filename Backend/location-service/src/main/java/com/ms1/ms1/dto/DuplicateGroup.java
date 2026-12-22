package com.ms1.ms1.dto;

import java.util.List;

/**
 * A set of cities that look like duplicates, with the reason they were grouped.
 * Examples of reasons: {@code "same name in the same country"}, {@code "same Open-Meteo id"},
 * {@code "same name within 1 km"}.
 */
public record DuplicateGroup(String reason, List<CityResponse> cities) {
}
