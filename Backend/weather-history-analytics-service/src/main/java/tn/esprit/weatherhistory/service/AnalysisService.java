package tn.esprit.weatherhistory.service;

import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.weatherhistory.client.ForecastClient;
import tn.esprit.weatherhistory.client.dto.CurrentWeatherDto;
import tn.esprit.weatherhistory.dto.*;
import tn.esprit.weatherhistory.entity.ObservationMeteo;
import tn.esprit.weatherhistory.exception.ResourceNotFoundException;
import tn.esprit.weatherhistory.repository.ObservationMeteoRepository;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Service d'analyse climatique avancée
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AnalysisService {

    private final ObservationMeteoRepository repository;
    private final ForecastClient forecastClient;

    @Transactional(readOnly = true)
    public StatistiquesResponse getStatistiques(String villeId, LocalDate from, LocalDate to) {
        List<ObservationMeteo> observations = repository
                .findByVilleIdAndDateObservationBetweenOrderByDateObservationAsc(villeId, from, to);

        if (observations.isEmpty()) {
            throw ResourceNotFoundException.ville(villeId);
        }

        // Calculs agrégés
        DoubleSummaryStatistics tempStats = observations.stream()
                .filter(o -> o.getTempMoy() != null)
                .mapToDouble(ObservationMeteo::getTempMoy)
                .summaryStatistics();

        double tempMinAbsolue = observations.stream()
                .filter(o -> o.getTempMin() != null)
                .mapToDouble(ObservationMeteo::getTempMin)
                .min().orElse(0.0);

        double tempMaxAbsolue = observations.stream()
                .filter(o -> o.getTempMax() != null)
                .mapToDouble(ObservationMeteo::getTempMax)
                .max().orElse(0.0);

        double totalPluie = observations.stream()
                .filter(o -> o.getPrecipitationMm() != null)
                .mapToDouble(ObservationMeteo::getPrecipitationMm)
                .sum();

        int nbJoursPluie = (int) observations.stream()
                .filter(o -> o.getPrecipitationMm() != null && o.getPrecipitationMm() > 0)
                .count();

        double ventMax = observations.stream()
                .filter(o -> o.getVentMaxKmh() != null)
                .mapToDouble(ObservationMeteo::getVentMaxKmh)
                .max().orElse(0.0);

        // Écart-type température
        double moyenne = tempStats.getAverage();
        double variance = observations.stream()
                .filter(o -> o.getTempMoy() != null)
                .mapToDouble(o -> Math.pow(o.getTempMoy() - moyenne, 2))
                .average().orElse(0.0);
        double ecartType = Math.sqrt(variance);

        // Jours remarquables
        Optional<ObservationMeteo> jourPlusChaud = repository
                .findFirstByVilleIdAndDateObservationBetweenOrderByTempMaxDesc(villeId, from, to);
        Optional<ObservationMeteo> jourPlusFroid = repository
                .findFirstByVilleIdAndDateObservationBetweenOrderByTempMinAsc(villeId, from, to);

        StatistiquesResponse.JourRemarquable plusChaud = jourPlusChaud.map(o ->
                new StatistiquesResponse.JourRemarquable(
                        o.getDateObservation(), o.getTempMax(),
                        String.format("%.1f°C", o.getTempMax()))).orElse(null);

        StatistiquesResponse.JourRemarquable plusFroid = jourPlusFroid.map(o ->
                new StatistiquesResponse.JourRemarquable(
                        o.getDateObservation(), o.getTempMin(),
                        String.format("%.1f°C", o.getTempMin()))).orElse(null);

        return new StatistiquesResponse(
                villeId, observations.get(0).getVilleNom(), from, to,
                tempMinAbsolue, tempMaxAbsolue, moyenne, ecartType,
                totalPluie, nbJoursPluie, ventMax,
                plusChaud, plusFroid, observations.size());
    }

    @Transactional(readOnly = true)
    public ComparaisonPeriodesResponse comparerPeriodes(
            String villeId, LocalDate periodAFrom, LocalDate periodATo,
            LocalDate periodBFrom, LocalDate periodBTo) {

        List<ObservationMeteo> periodeA = repository
                .findByVilleIdAndDateObservationBetweenOrderByDateObservationAsc(villeId, periodAFrom, periodATo);
        List<ObservationMeteo> periodeB = repository
                .findByVilleIdAndDateObservationBetweenOrderByDateObservationAsc(villeId, periodBFrom, periodBTo);

        if (periodeA.isEmpty() || periodeB.isEmpty()) {
            throw new IllegalArgumentException("Données insuffisantes pour la comparaison");
        }

        ComparaisonPeriodesResponse.PeriodeStats statsA = calculerStatsPeriode(periodAFrom, periodATo, periodeA);
        ComparaisonPeriodesResponse.PeriodeStats statsB = calculerStatsPeriode(periodBFrom, periodBTo, periodeB);

        // Calcul des écarts
        double ecartTemp = statsB.tempMoyenne() - statsA.tempMoyenne();
        double ecartTempPct = (ecartTemp / statsA.tempMoyenne()) * 100;
        double ecartPluie = statsB.totalPluieMm() - statsA.totalPluieMm();
        double ecartPluiePct = statsA.totalPluieMm() > 0 
                ? (ecartPluie / statsA.totalPluieMm()) * 100 : 0;

        String interpretation = String.format("%s, %s",
                ecartTemp > 1 ? "Plus chaud" : ecartTemp < -1 ? "Plus froid" : "Température similaire",
                ecartPluie > 10 ? "Plus humide" : ecartPluie < -10 ? "Plus sec" : "Pluviométrie similaire");

        ComparaisonPeriodesResponse.Ecarts ecarts = new ComparaisonPeriodesResponse.Ecarts(
                ecartTemp, ecartTempPct, ecartPluie, ecartPluiePct, interpretation);

        String villeNom = periodeA.get(0).getVilleNom();
        return new ComparaisonPeriodesResponse(villeId, villeNom, statsA, statsB, ecarts);
    }

    @Transactional(readOnly = true)
    public VsCurrentResponse comparerAvecActuel(String villeId) {
        LocalDate today = LocalDate.now();
        
        // Moyenne historique pour ce jour/mois sur toutes les années disponibles
        List<ObservationMeteo> historique = repository
                .findByVilleIdAndDateObservationBetweenOrderByDateObservationAsc(
                        villeId, today.minusYears(10), today.minusDays(1));

        // Filtrer les mêmes jour et mois
        List<ObservationMeteo> memeJourMois = historique.stream()
                .filter(o -> o.getDateObservation().getMonth() == today.getMonth() &&
                             o.getDateObservation().getDayOfMonth() == today.getDayOfMonth())
                .toList();

        if (memeJourMois.isEmpty()) {
            throw new IllegalArgumentException("Aucune donnée historique pour ce jour");
        }

        double tempMoyHisto = memeJourMois.stream()
                .filter(o -> o.getTempMoy() != null)
                .mapToDouble(ObservationMeteo::getTempMoy)
                .average().orElse(0.0);

        VsCurrentResponse.MoyenneHistorique moyHisto = new VsCurrentResponse.MoyenneHistorique(
                String.format("Moyenne historique pour le %d %s (sur %d ans)",
                        today.getDayOfMonth(), today.getMonth(), memeJourMois.size()),
                tempMoyHisto, null, null, memeJourMois.size());

        // Météo actuelle depuis MS3 (avec résilience)
        VsCurrentResponse.MeteoActuelle current;
        VsCurrentResponse.Ecart ecart;
        String interpretation;

        try {
            CurrentWeatherDto currentWeather = forecastClient.getCurrentWeather(villeId);
            
            if (currentWeather != null) {
                current = new VsCurrentResponse.MeteoActuelle(
                        "MS3 (forecast-service)",
                        currentWeather.tempMoy(), currentWeather.tempMin(),
                        currentWeather.tempMax(), null);

                double diff = currentWeather.tempMoy() - tempMoyHisto;
                String tendance = diff > 2 ? "Plus chaud que la normale" :
                                 diff < -2 ? "Plus froid que la normale" : "Dans la normale";

                ecart = new VsCurrentResponse.Ecart(diff, tendance);
                interpretation = String.format("Écart de %.1f°C par rapport à l'historique", diff);
            } else {
                current = new VsCurrentResponse.MeteoActuelle(
                        null, null, null, null, "MS3 indisponible");
                ecart = null;
                interpretation = "Comparaison impossible (MS3 indisponible)";
            }
        } catch (FeignException e) {
            log.warn("MS3 injoignable : {}", e.getMessage());
            current = new VsCurrentResponse.MeteoActuelle(
                    null, null, null, null, "Service météo indisponible");
            ecart = null;
            interpretation = "Comparaison impossible (MS3 injoignable)";
        }

        String villeNom = memeJourMois.get(0).getVilleNom();
        return new VsCurrentResponse(villeId, villeNom, moyHisto, current, ecart, interpretation);
    }

    private ComparaisonPeriodesResponse.PeriodeStats calculerStatsPeriode(
            LocalDate from, LocalDate to, List<ObservationMeteo> observations) {

        double tempMoy = observations.stream()
                .filter(o -> o.getTempMoy() != null)
                .mapToDouble(ObservationMeteo::getTempMoy)
                .average().orElse(0.0);

        double totalPluie = observations.stream()
                .filter(o -> o.getPrecipitationMm() != null)
                .mapToDouble(ObservationMeteo::getPrecipitationMm)
                .sum();

        double ventMaxMoy = observations.stream()
                .filter(o -> o.getVentMaxKmh() != null)
                .mapToDouble(ObservationMeteo::getVentMaxKmh)
                .average().orElse(0.0);

        return new ComparaisonPeriodesResponse.PeriodeStats(
                from, to, tempMoy, totalPluie, ventMaxMoy, observations.size());
    }
}
