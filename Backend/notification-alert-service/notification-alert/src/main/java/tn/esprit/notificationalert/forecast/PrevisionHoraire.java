package tn.esprit.notificationalert.forecast;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@JsonIgnoreProperties(ignoreUnknown = true)
public record PrevisionHoraire(
        String id,
        String villeId,
        LocalDateTime dateHeure,
        BigDecimal temperature,
        Integer probabilitePluie,
        String condition,
        String source,
        String modifiePar,
        LocalDateTime modifieLe) {
}