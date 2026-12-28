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

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.IsoFields;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import java.util.function.Function;

/**
 * Service d'analyse climatique avancée.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AnalysisService {

    private static final String[] MOIS_LIBELLES = {
            "Janvier", "Février", "Mars", "Avril", "Mai", "Juin",
            "Juillet", "Août", "Septembre", "Octobre", "Novembre", "Décembre"
    };

    private final ObservationMeteoRepository repository;
    private final ForecastClient forecastClient;

    @Transactional(readOnly = true)
    public StatistiquesResponse getStatistiques(String villeId, LocalDate from, LocalDate to) {
        List<ObservationMeteo> observations = chargerObservations(villeId, from, to);

        DoubleSummaryStatistics tempStats = observations.stream()
                .filter(o -> o.getTempMoy() != null)
                .mapToDouble(ObservationMeteo::getTempMoy)
                .summaryStatistics();

        Double tempMinAbsolue = observations.stream()
                .filter(o -> o.getTempMin() != null)
                .map(ObservationMeteo::getTempMin)
                .min(Double::compare)
                .orElse(null);

        Double tempMaxAbsolue = observations.stream()
                .filter(o -> o.getTempMax() != null)
                .map(ObservationMeteo::getTempMax)
                .max(Double::compare)
                .orElse(null);

        Double totalPluie = somme(observations, ObservationMeteo::getPrecipitationMm);
        int nbJoursPluie = (int) observations.stream()
                .filter(o -> o.getPrecipitationMm() != null && o.getPrecipitationMm() > 0)
                .count();

        Double ventMax = observations.stream()
                .filter(o -> o.getVentMaxKmh() != null)
                .map(ObservationMeteo::getVentMaxKmh)
                .max(Double::compare)
                .orElse(null);

        Double moyenne = tempStats.getCount() > 0 ? tempStats.getAverage() : null;
        double variance = tempStats.getCount() > 0
                ? observations.stream()
                        .filter(o -> o.getTempMoy() != null)
                        .mapToDouble(o -> Math.pow(o.getTempMoy() - tempStats.getAverage(), 2))
                        .average().orElse(0.0)
                : 0.0;
        double ecartType = Math.sqrt(variance);

        Optional<ObservationMeteo> jourPlusChaud = repository
                .findFirstByVilleIdAndDateObservationBetweenOrderByTempMaxDesc(villeId, from, to);
        Optional<ObservationMeteo> jourPlusFroid = repository
                .findFirstByVilleIdAndDateObservationBetweenOrderByTempMinAsc(villeId, from, to);

        StatistiquesResponse.JourRemarquable plusChaud = jourPlusChaud.map(o ->
                new StatistiquesResponse.JourRemarquable(
                        o.getDateObservation(), o.getTempMax(),
                        String.format("%.1f °C", o.getTempMax()))).orElse(null);

        StatistiquesResponse.JourRemarquable plusFroid = jourPlusFroid.map(o ->
                new StatistiquesResponse.JourRemarquable(
                        o.getDateObservation(), o.getTempMin(),
                        String.format("%.1f °C", o.getTempMin()))).orElse(null);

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

        validerPeriode(periodAFrom, periodATo);
        validerPeriode(periodBFrom, periodBTo);

        List<ObservationMeteo> periodeA = repository
                .findByVilleIdAndDateObservationBetweenOrderByDateObservationAsc(villeId, periodAFrom, periodATo);
        List<ObservationMeteo> periodeB = repository
                .findByVilleIdAndDateObservationBetweenOrderByDateObservationAsc(villeId, periodBFrom, periodBTo);

        if (periodeA.isEmpty() || periodeB.isEmpty()) {
            throw new IllegalArgumentException("Données insuffisantes pour la comparaison");
        }

        ComparaisonPeriodesResponse.PeriodeStats statsA = calculerStatsPeriode(periodAFrom, periodATo, periodeA);
        ComparaisonPeriodesResponse.PeriodeStats statsB = calculerStatsPeriode(periodBFrom, periodBTo, periodeB);

        double ecartTemp = statsB.tempMoyenne() - statsA.tempMoyenne();
        Double ecartTempPct = statsA.tempMoyenne() != 0
                ? (ecartTemp / statsA.tempMoyenne()) * 100 : null;
        double ecartPluie = statsB.totalPluieMm() - statsA.totalPluieMm();
        Double ecartPluiePct = statsA.totalPluieMm() > 0
                ? (ecartPluie / statsA.totalPluieMm()) * 100 : null;

        String interpretation = String.format("%s, %s",
                ecartTemp > 1 ? "Plus chaud" : ecartTemp < -1 ? "Plus froid" : "Température similaire",
                ecartPluie > 10 ? "Plus humide" : ecartPluie < -10 ? "Plus sec" : "Pluviométrie similaire");

        ComparaisonPeriodesResponse.Ecarts ecarts = new ComparaisonPeriodesResponse.Ecarts(
                arrondir(ecartTemp, 2), arrondir(ecartTempPct, 1),
                arrondir(ecartPluie, 2), arrondir(ecartPluiePct, 1), interpretation);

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

        Double tempMoyHisto = moyenne(memeJourMois, ObservationMeteo::getTempMoy);
        if (tempMoyHisto == null) {
            tempMoyHisto = 0.0;
        }
        tempMoyHisto = arrondir(tempMoyHisto, 2);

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

            if (currentWeather != null && currentWeather.temperature() != null) {
                current = new VsCurrentResponse.MeteoActuelle(
                        "MS3 (forecast-service)",
                        currentWeather.temperature(), null,
                        null, null);

                double diff = arrondir(currentWeather.temperature() - tempMoyHisto, 2);
                String tendance = diff > 2 ? "Plus chaud que la normale" :
                                 diff < -2 ? "Plus froid que la normale" : "Dans la normale";

                ecart = new VsCurrentResponse.Ecart(diff, tendance);
                interpretation = String.format("Écart de %.1f °C par rapport à l'historique", diff);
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

    /**
     * Évolution agrégée par jour, semaine ISO ou mois sur une période.
     */
    @Transactional(readOnly = true)
    public EvolutionResponse getEvolution(
            String villeId, LocalDate from, LocalDate to, EvolutionResponse.Granularite granularite) {
        if (granularite == null) {
            throw new IllegalArgumentException("La granularité est obligatoire (DAY, WEEK ou MONTH)");
        }
        List<ObservationMeteo> observations = chargerObservations(villeId, from, to);

        Map<Periode, List<ObservationMeteo>> groupes = new TreeMap<>(Comparator.comparing(Periode::debut));
        for (ObservationMeteo observation : observations) {
            Periode periode = periodePour(observation.getDateObservation(), from, to, granularite);
            groupes.computeIfAbsent(periode, ignored -> new ArrayList<>()).add(observation);
        }

        List<EvolutionResponse.PointEvolution> serie = groupes.entrySet().stream()
                .map(entry -> {
                    Periode periode = entry.getKey();
                    List<ObservationMeteo> valeurs = entry.getValue();
                    return new EvolutionResponse.PointEvolution(
                            periode.label(),
                            periode.debut(),
                            periode.fin(),
                            arrondir(moyenne(valeurs, ObservationMeteo::getTempMoy), 2),
                            arrondir(somme(valeurs, ObservationMeteo::getPrecipitationMm), 2),
                            arrondir(moyenne(valeurs, ObservationMeteo::getVentMaxKmh), 2),
                            valeurs.size());
                })
                .toList();

        return new EvolutionResponse(
                villeId, observations.get(0).getVilleNom(), from, to, granularite, serie);
    }

    /**
     * Normales mensuelles : moyennes de température/vent/humidité et cumuls de pluie moyens
     * par mois calendaire sur la période demandée.
     */
    @Transactional(readOnly = true)
    public ClimatologieMensuelleResponse getClimatologie(String villeId, LocalDate from, LocalDate to) {
        List<ObservationMeteo> observations = chargerObservations(villeId, from, to);

        int nbAnnees = (int) observations.stream()
                .mapToInt(o -> o.getDateObservation().getYear())
                .distinct()
                .count();

        Map<Integer, List<ObservationMeteo>> parMois = new TreeMap<>();
        for (ObservationMeteo observation : observations) {
            parMois.computeIfAbsent(observation.getDateObservation().getMonthValue(), ignored -> new ArrayList<>())
                    .add(observation);
        }

        List<ClimatologieMensuelleResponse.MoisClimatologie> mois = new ArrayList<>(12);
        for (int m = 1; m <= 12; m++) {
            List<ObservationMeteo> valeurs = parMois.getOrDefault(m, List.of());
            if (valeurs.isEmpty()) {
                mois.add(new ClimatologieMensuelleResponse.MoisClimatologie(
                        m, MOIS_LIBELLES[m - 1], 0, 0,
                        null, null, null, null, null, null, null));
                continue;
            }

            int nbAnneesObservees = (int) valeurs.stream()
                    .mapToInt(o -> o.getDateObservation().getYear())
                    .distinct()
                    .count();

            // Précipitations : total par année pour ce mois, puis moyenne sur les années renseignées
            Map<Integer, List<ObservationMeteo>> parAnnee = new TreeMap<>();
            for (ObservationMeteo observation : valeurs) {
                if (observation.getPrecipitationMm() != null) {
                    parAnnee.computeIfAbsent(observation.getDateObservation().getYear(), ignored -> new ArrayList<>())
                            .add(observation);
                }
            }
            Double precipitationMoyenne = null;
            Double nbJoursPluieMoyen = null;
            if (!parAnnee.isEmpty()) {
                double totalPluie = 0.0;
                double totalJoursPluie = 0.0;
                for (List<ObservationMeteo> valeursAnnee : parAnnee.values()) {
                    totalPluie += valeursAnnee.stream()
                            .mapToDouble(ObservationMeteo::getPrecipitationMm)
                            .sum();
                    totalJoursPluie += valeursAnnee.stream()
                            .filter(o -> o.getPrecipitationMm() > 0)
                            .count();
                }
                precipitationMoyenne = arrondir(totalPluie / parAnnee.size(), 2);
                nbJoursPluieMoyen = arrondir(totalJoursPluie / parAnnee.size(), 1);
            }

            mois.add(new ClimatologieMensuelleResponse.MoisClimatologie(
                    m,
                    MOIS_LIBELLES[m - 1],
                    valeurs.size(),
                    nbAnneesObservees,
                    arrondir(moyenne(valeurs, ObservationMeteo::getTempMin), 2),
                    arrondir(moyenne(valeurs, ObservationMeteo::getTempMax), 2),
                    arrondir(moyenne(valeurs, ObservationMeteo::getTempMoy), 2),
                    precipitationMoyenne,
                    nbJoursPluieMoyen,
                    arrondir(moyenne(valeurs, ObservationMeteo::getVentMaxKmh), 2),
                    arrondir(moyenne(valeurs, ObservationMeteo::getHumiditePct), 2)));
        }

        ClimatologieMensuelleResponse.MoisClimatologie plusChaud = mois.stream()
                .filter(m -> m.tempMoyenne() != null)
                .max(Comparator.comparingDouble(ClimatologieMensuelleResponse.MoisClimatologie::tempMoyenne))
                .orElse(null);
        ClimatologieMensuelleResponse.MoisClimatologie plusFroid = mois.stream()
                .filter(m -> m.tempMoyenne() != null)
                .min(Comparator.comparingDouble(ClimatologieMensuelleResponse.MoisClimatologie::tempMoyenne))
                .orElse(null);
        ClimatologieMensuelleResponse.MoisClimatologie plusPluvieux = mois.stream()
                .filter(m -> m.precipitationMoyenneMm() != null)
                .max(Comparator.comparingDouble(ClimatologieMensuelleResponse.MoisClimatologie::precipitationMoyenneMm))
                .orElse(null);
        ClimatologieMensuelleResponse.MoisClimatologie plusSec = mois.stream()
                .filter(m -> m.precipitationMoyenneMm() != null)
                .min(Comparator.comparingDouble(ClimatologieMensuelleResponse.MoisClimatologie::precipitationMoyenneMm))
                .orElse(null);

        return new ClimatologieMensuelleResponse(
                villeId,
                observations.get(0).getVilleNom(),
                from,
                to,
                nbAnnees,
                observations.size(),
                plusChaud != null ? plusChaud.libelle() : null,
                plusFroid != null ? plusFroid.libelle() : null,
                plusPluvieux != null ? plusPluvieux.libelle() : null,
                plusSec != null ? plusSec.libelle() : null,
                mois);
    }

    /**
     * Records climatiques sur tout l'historique disponible d'une ville.
     */
    @Transactional(readOnly = true)
    public RecordsClimatiquesResponse getRecords(String villeId) {
        List<ObservationMeteo> observations = repository.findByVilleIdOrderByDateObservationAsc(villeId);
        if (observations.isEmpty()) {
            throw ResourceNotFoundException.ville(villeId);
        }

        return new RecordsClimatiquesResponse(
                villeId,
                observations.get(0).getVilleNom(),
                observations.get(0).getDateObservation(),
                observations.get(observations.size() - 1).getDateObservation(),
                observations.size(),
                recordMax(observations, ObservationMeteo::getTempMax),
                recordMin(observations, ObservationMeteo::getTempMin),
                recordMax(observations, ObservationMeteo::getPrecipitationMm),
                recordMax(observations, ObservationMeteo::getVentMaxKmh),
                recordMax(observations, ObservationMeteo::getHumiditePct));
    }

    /**
     * Indicateurs agro-climatiques (jours chauds, gel, pluies intenses, sécheresse, GDD).
     */
    @Transactional(readOnly = true)
    public IndicateursClimatiquesResponse getIndicateurs(String villeId, LocalDate from, LocalDate to) {
        List<ObservationMeteo> observations = chargerObservations(villeId, from, to);

        int joursEte = 0;
        int joursChauds = 0;
        int joursTresChauds = 0;
        int nuitsTropicales = 0;
        int joursGel = 0;
        int joursPluvieux = 0;
        int joursFortePluie = 0;
        int joursSecs = 0;

        int serieSeche = 0;
        int plusLongueSecheresse = 0;
        int seriePluvieuse = 0;
        int plusLonguePeriodePluvieuse = 0;
        int serieChaleur = 0;
        int plusLongueVagueChaleur = 0;

        double degresJours = 0.0;
        boolean aDesDonneesDeTemperature = false;
        LocalDate datePrecedente = null;

        for (ObservationMeteo observation : observations) {
            boolean joursConsecutifs = datePrecedente != null
                    && observation.getDateObservation().equals(datePrecedente.plusDays(1));
            if (!joursConsecutifs) {
                serieSeche = 0;
                seriePluvieuse = 0;
                serieChaleur = 0;
            }

            Double tempMax = observation.getTempMax();
            if (tempMax != null) {
                if (tempMax >= 25) joursEte++;
                if (tempMax >= 30) joursChauds++;
                if (tempMax >= 35) joursTresChauds++;
                if (tempMax >= 35) {
                    serieChaleur++;
                    plusLongueVagueChaleur = Math.max(plusLongueVagueChaleur, serieChaleur);
                } else {
                    serieChaleur = 0;
                }
            } else {
                serieChaleur = 0;
            }

            Double tempMin = observation.getTempMin();
            if (tempMin != null) {
                if (tempMin >= 20) nuitsTropicales++;
                if (tempMin < 0) joursGel++;
            }

            Double precipitation = observation.getPrecipitationMm();
            if (precipitation != null) {
                if (precipitation >= 1.0) {
                    joursPluvieux++;
                    seriePluvieuse++;
                    serieSeche = 0;
                    plusLonguePeriodePluvieuse = Math.max(plusLonguePeriodePluvieuse, seriePluvieuse);
                } else {
                    joursSecs++;
                    serieSeche++;
                    seriePluvieuse = 0;
                    plusLongueSecheresse = Math.max(plusLongueSecheresse, serieSeche);
                }
                if (precipitation >= 20.0) joursFortePluie++;
            } else {
                serieSeche = 0;
                seriePluvieuse = 0;
            }

            Double tempMoy = observation.getTempMoy();
            if (tempMoy == null && tempMax != null && tempMin != null) {
                tempMoy = (tempMax + tempMin) / 2.0;
            }
            if (tempMoy != null) {
                degresJours += Math.max(0.0, tempMoy - 10.0);
                aDesDonneesDeTemperature = true;
            }

            datePrecedente = observation.getDateObservation();
        }

        return new IndicateursClimatiquesResponse(
                villeId,
                observations.get(0).getVilleNom(),
                from,
                to,
                observations.size(),
                joursEte,
                joursChauds,
                joursTresChauds,
                nuitsTropicales,
                joursGel,
                joursPluvieux,
                joursFortePluie,
                joursSecs,
                plusLongueSecheresse,
                plusLonguePeriodePluvieuse,
                plusLongueVagueChaleur,
                aDesDonneesDeTemperature ? arrondir(degresJours, 2) : null);
    }

    private ComparaisonPeriodesResponse.PeriodeStats calculerStatsPeriode(
            LocalDate from, LocalDate to, List<ObservationMeteo> observations) {

        double tempMoy = moyenne(observations, ObservationMeteo::getTempMoy) == null
                ? 0.0 : moyenne(observations, ObservationMeteo::getTempMoy);
        Double pluie = somme(observations, ObservationMeteo::getPrecipitationMm);
        double totalPluie = pluie == null ? 0.0 : pluie;
        double ventMaxMoy = moyenne(observations, ObservationMeteo::getVentMaxKmh) == null
                ? 0.0 : moyenne(observations, ObservationMeteo::getVentMaxKmh);

        return new ComparaisonPeriodesResponse.PeriodeStats(
                from, to, arrondir(tempMoy, 2), arrondir(totalPluie, 2),
                arrondir(ventMaxMoy, 2), observations.size());
    }

    private List<ObservationMeteo> chargerObservations(String villeId, LocalDate from, LocalDate to) {
        validerPeriode(from, to);
        List<ObservationMeteo> observations = repository
                .findByVilleIdAndDateObservationBetweenOrderByDateObservationAsc(villeId, from, to);
        if (observations.isEmpty()) {
            throw ResourceNotFoundException.ville(villeId);
        }
        return observations;
    }

    private void validerPeriode(LocalDate from, LocalDate to) {
        if (from == null || to == null) {
            throw new IllegalArgumentException("Les dates de début et de fin sont obligatoires");
        }
        if (from.isAfter(to)) {
            throw new IllegalArgumentException("La date de début doit être <= date de fin");
        }
    }

    private Periode periodePour(
            LocalDate date, LocalDate from, LocalDate to, EvolutionResponse.Granularite granularite) {
        return switch (granularite) {
            case DAY -> new Periode(date, date, date.toString());
            case WEEK -> {
                LocalDate debutSemaine = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
                LocalDate finSemaine = debutSemaine.plusDays(6);
                int anneeIso = date.get(IsoFields.WEEK_BASED_YEAR);
                int semaineIso = date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR);
                yield new Periode(
                        debutSemaine.isBefore(from) ? from : debutSemaine,
                        finSemaine.isAfter(to) ? to : finSemaine,
                        String.format("%d-W%02d", anneeIso, semaineIso));
            }
            case MONTH -> {
                YearMonth anneeMois = YearMonth.from(date);
                LocalDate debutMois = anneeMois.atDay(1);
                LocalDate finMois = anneeMois.atEndOfMonth();
                yield new Periode(
                        debutMois.isBefore(from) ? from : debutMois,
                        finMois.isAfter(to) ? to : finMois,
                        anneeMois.toString());
            }
        };
    }

    private RecordsClimatiquesResponse.JourRecord recordMax(
            List<ObservationMeteo> observations, Function<ObservationMeteo, Double> extracteur) {
        ObservationMeteo meilleur = null;
        Double meilleureValeur = null;
        for (ObservationMeteo observation : observations) {
            Double valeur = extracteur.apply(observation);
            if (valeur == null) continue;
            if (meilleureValeur == null || valeur > meilleureValeur) {
                meilleureValeur = valeur;
                meilleur = observation;
            }
        }
        return meilleur == null ? null
                : new RecordsClimatiquesResponse.JourRecord(meilleur.getDateObservation(), meilleureValeur);
    }

    private RecordsClimatiquesResponse.JourRecord recordMin(
            List<ObservationMeteo> observations, Function<ObservationMeteo, Double> extracteur) {
        ObservationMeteo meilleur = null;
        Double meilleureValeur = null;
        for (ObservationMeteo observation : observations) {
            Double valeur = extracteur.apply(observation);
            if (valeur == null) continue;
            if (meilleureValeur == null || valeur < meilleureValeur) {
                meilleureValeur = valeur;
                meilleur = observation;
            }
        }
        return meilleur == null ? null
                : new RecordsClimatiquesResponse.JourRecord(meilleur.getDateObservation(), meilleureValeur);
    }

    private static Double moyenne(
            List<ObservationMeteo> observations, Function<ObservationMeteo, Double> extracteur) {
        double somme = 0.0;
        int count = 0;
        for (ObservationMeteo observation : observations) {
            Double valeur = extracteur.apply(observation);
            if (valeur != null) {
                somme += valeur;
                count++;
            }
        }
        return count == 0 ? null : somme / count;
    }

    private static Double somme(
            List<ObservationMeteo> observations, Function<ObservationMeteo, Double> extracteur) {
        double somme = 0.0;
        int count = 0;
        for (ObservationMeteo observation : observations) {
            Double valeur = extracteur.apply(observation);
            if (valeur != null) {
                somme += valeur;
                count++;
            }
        }
        return count == 0 ? null : somme;
    }

    private static Double arrondir(Double valeur, int decimales) {
        if (valeur == null || valeur.isNaN() || valeur.isInfinite()) return null;
        double facteur = Math.pow(10, decimales);
        return Math.round(valeur * facteur) / facteur;
    }

    private record Periode(LocalDate debut, LocalDate fin, String label) {
    }
}
