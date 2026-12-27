package tn.esprit.airqualityuvservice.service;

import org.springframework.stereotype.Component;
import tn.esprit.airqualityuvservice.model.ReleveAirQualityUV;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;

@Component
public class AirQualityHistoryMerger {

    public List<ReleveAirQualityUV> merge(
            List<ReleveAirQualityUV> imported,
            List<ReleveAirQualityUV> existing) {

        return merge(imported, existing, Set.of());
    }

    public List<ReleveAirQualityUV> merge(
            List<ReleveAirQualityUV> imported,
            List<ReleveAirQualityUV> existing,
            Set<Instant> deletedTimestamps) {

        TreeMap<Instant, ReleveAirQualityUV> byTime = new TreeMap<>();

        // Ajouter les relevés Open-Meteo importés.
        for (ReleveAirQualityUV releve : imported) {
            byTime.put(releve.getTimestamp(), releve);
        }

        // À la même heure, privilégier le relevé existant.
        for (ReleveAirQualityUV releve : existing) {
            byTime.put(releve.getTimestamp(), releve);
        }

        // Masquer les heures marquées comme supprimées.
        for (Instant timestamp : deletedTimestamps) {
            byTime.remove(timestamp);
        }

        return List.copyOf(byTime.values());
    }
}