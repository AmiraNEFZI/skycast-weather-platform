package tn.esprit.airqualityuvservice.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record VilleDto(
        Long id,
        String name,
        Double latitude,
        Double longitude
) {
}
