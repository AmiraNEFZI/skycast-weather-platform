package tn.esprit.weatherhistory.client.dto;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * DTO de météo actuelle depuis MS3 (GET /api/forecasts/actuelle/{villeId}).
 * MS3 renvoie une température instantanée ; elle est exposée comme min/max/moy
 * pour les comparaisons de l'historique.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record CurrentWeatherDto(
        String villeId,
        String cityName,
        Double tempMin,
        Double tempMax,
        Double tempMoy
) {
    @JsonCreator
    public static CurrentWeatherDto fromMs3(
            @JsonProperty("villeId") String villeId,
            @JsonProperty("cityName") String cityName,
            @JsonProperty("temperature") Double temperature) {
        return new CurrentWeatherDto(villeId, cityName, temperature, temperature, temperature);
    }
}
