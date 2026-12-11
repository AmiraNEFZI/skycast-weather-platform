package com.ms1.ms1.dto;

/** A city found near a point, with its distance in kilometres (rounded to 2 decimals). */
public record NearbyCityResponse(CityResponse city, double distanceKm) {
}
