package tn.esprit.airqualityuvservice.dto;

import jakarta.validation.constraints.*;
import lombok.Data;

import java.time.Instant;

@Data
public class ReleveRequest {

    @NotNull(message = "L'identifiant de la ville est obligatoire")
    @Positive(message = "L'identifiant de la ville doit etre positif")
    private Integer villeId;

    @NotNull(message = "Le timestamp est obligatoire")
    @PastOrPresent(message = "Le timestamp ne peut pas etre futur")
    private Instant timestamp;

    @NotNull(message = "L'AQI est obligatoire")
    @PositiveOrZero(message = "L'AQI ne peut pas etre negatif")
    private Integer usAqi;

    @NotNull(message = "PM2.5 est obligatoire")
    @PositiveOrZero(message = "PM2.5 ne peut pas etre negatif")
    private Double pm25;

    @NotNull(message = "PM10 est obligatoire")
    @PositiveOrZero(message = "PM10 ne peut pas etre negatif")
    private Double pm10;

    @NotNull(message = "L'indice UV est obligatoire")
    @PositiveOrZero(message = "L'indice UV ne peut pas etre negatif")
    private Double uvIndex;
}