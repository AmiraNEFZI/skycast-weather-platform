package tn.esprit.airqualityuvservice.service;

import org.junit.jupiter.api.Test;
import tn.esprit.airqualityuvservice.model.ReleveAirQualityUV;

import java.time.Instant;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class AirQualityHistoryMergerTest {

    @Test
    void privilegieLeReleveExistantPourUneMemeHeure() {
        Instant heure1 = Instant.parse("2026-12-27T10:00:00Z");
        Instant heure2 = Instant.parse("2026-12-27T11:00:00Z");

        ReleveAirQualityUV importe = ReleveAirQualityUV.builder()
                .villeId(1L)
                .timestamp(heure1)
                .usAqi(40)
                .source("OPEN_METEO")
                .build();

        ReleveAirQualityUV manuel = ReleveAirQualityUV.builder()
                .villeId(1L)
                .timestamp(heure1)
                .usAqi(55)
                .source("MANUAL")
                .build();

        ReleveAirQualityUV autreHeure = ReleveAirQualityUV.builder()
                .villeId(1L)
                .timestamp(heure2)
                .usAqi(45)
                .source("OPEN_METEO")
                .build();

        List<ReleveAirQualityUV> resultat =
                new AirQualityHistoryMerger().merge(
                        List.of(autreHeure, importe),
                        List.of(manuel)
                );

        assertEquals(2, resultat.size());
        assertEquals(heure1, resultat.get(0).getTimestamp());
        assertEquals(55, resultat.get(0).getUsAqi());
        assertEquals("MANUAL", resultat.get(0).getSource());
        assertEquals(heure2, resultat.get(1).getTimestamp());
    }

    @Test
    void masqueUnReleveMarqueCommeSupprime() {
        Instant heure = Instant.parse("2026-12-27T10:00:00Z");

        ReleveAirQualityUV importe = ReleveAirQualityUV.builder()
                .villeId(1L)
                .timestamp(heure)
                .usAqi(40)
                .source("OPEN_METEO")
                .build();

        ReleveAirQualityUV existant = ReleveAirQualityUV.builder()
                .villeId(1L)
                .timestamp(heure)
                .usAqi(55)
                .source("MANUAL")
                .build();

        List<ReleveAirQualityUV> resultat =
                new AirQualityHistoryMerger().merge(
                        List.of(importe),
                        List.of(existant),
                        Set.of(heure)
                );

        assertTrue(resultat.isEmpty(), "Le relevé supprimé doit être masqué");
    }
}
