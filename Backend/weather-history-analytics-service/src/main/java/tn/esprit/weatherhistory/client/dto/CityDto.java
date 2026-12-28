package tn.esprit.weatherhistory.client.dto;

/**
 * DTO de ville depuis MS1 (location-service)
 */
public record CityDto(
        Long id,              // cityId numérique
        String name,          // Nom de la ville
        Double latitude,
        Double longitude,
        String country
) {}
