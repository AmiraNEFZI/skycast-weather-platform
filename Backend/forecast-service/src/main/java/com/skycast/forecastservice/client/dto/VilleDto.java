package com.skycast.forecastservice.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

/**
 * Représentation simplifiée d'une ville telle que renvoyée par MS1.
 * Seuls les champs utilisés par MS3 sont déclarés.
 * Contrat MS1: l'ID retourné est un Long (1=Tunis, 2=Sousse)
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class VilleDto {
    private Long id;
    private String name;
    private Double latitude;
    private Double longitude;
    private String timezone;
}
