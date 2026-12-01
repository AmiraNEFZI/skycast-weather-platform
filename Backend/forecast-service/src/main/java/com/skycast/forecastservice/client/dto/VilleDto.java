package com.skycast.forecastservice.client.dto;

import lombok.Data;

/**
 * Représentation simplifiée d'une ville telle que renvoyée par MS1.
 * Seuls les champs utilisés par MS3 sont déclarés.
 */
@Data
public class VilleDto {
    private String id;
    private String nom;
    private Double latitude;
    private Double longitude;
    private String timezone;
}
