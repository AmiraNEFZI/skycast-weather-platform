package tn.esprit.notificationalert.forecast;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

public record ForecastSnapshot(
        String identifiant,
        Long localisationId,
        String cityName,
        Instant actualiseLe,
        ZoneId fuseau,
        List<PrevisionHoraire> previsions) {

    public ForecastSnapshot {
        if (previsions != null) {
            previsions = List.copyOf(previsions);
        }
    }
}
