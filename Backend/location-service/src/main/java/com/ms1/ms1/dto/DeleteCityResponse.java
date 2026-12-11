package com.ms1.ms1.dto;

/** Body returned after a city is deleted. */
public record DeleteCityResponse(Long cityId, String message) {
}
