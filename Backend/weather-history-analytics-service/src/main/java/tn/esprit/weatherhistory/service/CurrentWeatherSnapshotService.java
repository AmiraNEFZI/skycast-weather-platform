package tn.esprit.weatherhistory.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.weatherhistory.client.ForecastClient;
import tn.esprit.weatherhistory.client.dto.CurrentWeatherDto;
import tn.esprit.weatherhistory.dto.ObservationResponse;
import tn.esprit.weatherhistory.entity.ObservationMeteo;
import tn.esprit.weatherhistory.entity.ObservationMeteo.SourceDonnees;
import tn.esprit.weatherhistory.exception.ConflitException;
import tn.esprit.weatherhistory.exception.ServiceIndisponibleException;
import tn.esprit.weatherhistory.repository.ObservationMeteoRepository;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;

/**
 * Enregistre la météo actuelle fournie par MS3 (forecast-service) comme observation
 * quotidienne dans l'historique. Plusieurs synchronisations le même jour enrichissent
 * le minimum et le maximum observés (source MS3) sans écraser une donnée manuelle
 * ou un import Open-Meteo déjà présent pour cette date.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CurrentWeatherSnapshotService {

    private final ObservationMeteoRepository repository;
    private final ForecastClient forecastClient;

    @Transactional
    public ObservationResponse synchroniserJourCourant(String villeId) {
        if (villeId == null || villeId.isBlank()) {
            throw new IllegalArgumentException("L'identifiant de ville est obligatoire");
        }

        CurrentWeatherDto actuel = forecastClient.getCurrentWeather(villeId);
        if (actuel == null || actuel.temperature() == null) {
            throw new ServiceIndisponibleException(
                    "Température actuelle indisponible depuis MS3 (forecast-service)");
        }

        LocalDate aujourdHui = LocalDate.now(ZoneOffset.UTC);
        LocalDate date = actuel.observationTime() != null
                ? LocalDate.ofInstant(actuel.observationTime(), ZoneOffset.UTC)
                : aujourdHui;
        if (date.isAfter(aujourdHui)) {
            date = aujourdHui;
        }

        Optional<ObservationMeteo> existante =
                repository.findByVilleIdAndDateObservation(villeId, date);

        if (existante.isPresent() && existante.get().getSource() != SourceDonnees.MS3) {
            ObservationMeteo dejaPresente = existante.get();
            throw new ConflitException(String.format(
                    "Une observation existe déjà pour ville '%s' le %s (source %s) ; "
                            + "la synchronisation MS3 ne l'écrase pas",
                    villeId, date, dejaPresente.getSource()));
        }

        boolean nouvelle = existante.isEmpty();
        ObservationMeteo observation = existante.orElseGet(ObservationMeteo::new);
        double temperature = actuel.temperature();

        if (nouvelle) {
            observation.setVilleId(villeId);
            observation.setDateObservation(date);
            observation.setTempMin(temperature);
            observation.setTempMax(temperature);
            observation.setTempMoy(temperature);
            observation.setVentMaxKmh(actuel.windSpeed());
            observation.setHumiditePct(actuel.relativeHumidity() != null
                    ? actuel.relativeHumidity().doubleValue() : null);
            observation.setSource(SourceDonnees.MS3);
        } else {
            double tempMin = observation.getTempMin() == null
                    ? temperature : Math.min(observation.getTempMin(), temperature);
            double tempMax = observation.getTempMax() == null
                    ? temperature : Math.max(observation.getTempMax(), temperature);
            observation.setTempMin(tempMin);
            observation.setTempMax(tempMax);
            observation.setTempMoy(arrondir((tempMin + tempMax) / 2.0));

            if (actuel.windSpeed() != null) {
                observation.setVentMaxKmh(observation.getVentMaxKmh() == null
                        ? actuel.windSpeed() : Math.max(observation.getVentMaxKmh(), actuel.windSpeed()));
            }
            if (actuel.relativeHumidity() != null) {
                observation.setHumiditePct(actuel.relativeHumidity().doubleValue());
            }
        }

        if (actuel.cityName() != null && !actuel.cityName().isBlank()) {
            observation.setVilleNom(actuel.cityName());
        } else if (observation.getVilleNom() == null || observation.getVilleNom().isBlank()) {
            observation.setVilleNom("Ville " + villeId);
        }

        ObservationMeteo saved = repository.save(observation);
        log.info("Synchronisation MS3 pour ville {} le {} : tempMin={}, tempMax={}, source={}",
                villeId, date, saved.getTempMin(), saved.getTempMax(), saved.getSource());

        return ObservationResponse.fromEntity(saved);
    }

    private static double arrondir(double valeur) {
        return Math.round(valeur * 100.0) / 100.0;
    }
}
