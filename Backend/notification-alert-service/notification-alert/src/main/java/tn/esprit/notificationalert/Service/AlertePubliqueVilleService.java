package tn.esprit.notificationalert.Service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.notificationalert.Entity.AlertePubliqueVille;
import tn.esprit.notificationalert.Repository.AlertePubliqueVilleRepository;
import tn.esprit.notificationalert.event.AlertCancelledEvent;
import tn.esprit.notificationalert.event.AlertIssuedEvent;
import tn.esprit.notificationalert.forecast.ForecastSnapshot;
import tn.esprit.notificationalert.forecast.PrevisionHoraire;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class AlertePubliqueVilleService {

    private static final String HEATWAVE = "HEATWAVE";
    private static final String RAIN_PROBABILITY_HIGH = "RAIN_PROBABILITY_HIGH";
    private static final int HEAT_MIN_HOURS_PER_DAY = 18;

    private final AlertePubliqueVilleRepository repository;
    private final AlertEventPublisher publisher;
    private final BigDecimal heatThresholdC;
    private final int heatConsecutiveDays;
    private final int rainProbabilityThreshold;
    private final int rainHorizonHours;

    public AlertePubliqueVilleService(
            AlertePubliqueVilleRepository repository,
            AlertEventPublisher publisher,
            @Value("${app.alertes-publiques.canicule.seuil-c:40}")
            BigDecimal heatThresholdC,
            @Value("${app.alertes-publiques.canicule.jours-consecutifs:2}")
            int heatConsecutiveDays,
            @Value("${app.alertes-publiques.pluie.probabilite-seuil:80}")
            int rainProbabilityThreshold,
            @Value("${app.alertes-publiques.pluie.horizon-heures:24}")
            int rainHorizonHours) {

        if (heatThresholdC == null
                || heatConsecutiveDays < 2
                || rainProbabilityThreshold < 0
                || rainProbabilityThreshold > 100
                || rainHorizonHours < 1
                || rainHorizonHours > 72) {

            throw new IllegalArgumentException(
                    "Configuration des alertes publiques invalide.");
        }

        this.repository = repository;
        this.publisher = publisher;
        this.heatThresholdC = heatThresholdC;
        this.heatConsecutiveDays = heatConsecutiveDays;
        this.rainProbabilityThreshold = rainProbabilityThreshold;
        this.rainHorizonHours = rainHorizonHours;
    }

    @Transactional
    public int traiter(ForecastSnapshot snapshot) {
        verifier(snapshot);

        int nombreEvenements = 0;
        Optional<Evaluation> canicule = evaluerCanicule(snapshot);
        if (canicule.isPresent()
                && traiterEvaluation(snapshot, HEATWAVE, canicule.get())) {
            nombreEvenements++;
        }

        Optional<Evaluation> pluie = evaluerProbabilitePluie(snapshot);
        if (pluie.isPresent()
                && traiterEvaluation(
                        snapshot,
                        RAIN_PROBABILITY_HIGH,
                        pluie.get())) {
            nombreEvenements++;
        }

        return nombreEvenements;
    }

    private boolean traiterEvaluation(
            ForecastSnapshot snapshot,
            String type,
            Evaluation evaluation) {

        AlertePubliqueVille state = repository
                .verrouillerParVilleEtType(snapshot.localisationId(), type)
                .orElseGet(() -> repository.saveAndFlush(
                        new AlertePubliqueVille(
                                snapshot.localisationId(),
                                type)));

        Instant actualiseLe = snapshot.actualiseLe()
                .truncatedTo(ChronoUnit.MICROS);
        if (state.getLastEvaluatedAt() != null
                && !actualiseLe.isAfter(state.getLastEvaluatedAt())) {
            return false;
        }

        state.setLastEvaluatedAt(actualiseLe);
        state.setConditionActive(evaluation.active());

        if (evaluation.active() == state.isPublishedActive()) {
            return false;
        }

        boolean sent;
        if (evaluation.active()) {
            String cityName = nomVille(snapshot);
            AlertIssuedEvent event = new AlertIssuedEvent(
                    state.getAlertId(),
                    snapshot.localisationId(),
                    snapshot.localisationId().toString(),
                    snapshot.cityName(),
                    type,
                    evaluation.severity(),
                    evaluation.title(),
                    "Alerte à " + cityName + " : " + evaluation.message(),
                    actualiseLe);
            sent = publisher.publier(event);
        } else {
            AlertCancelledEvent event = new AlertCancelledEvent(
                    state.getAlertId(),
                    snapshot.localisationId(),
                    snapshot.localisationId().toString(),
                    "Le critère de prévision n’est plus satisfait.",
                    actualiseLe);
            sent = publisher.publier(event);
        }

        if (sent) {
            state.markPublished(evaluation.active());
        }
        return sent;
    }

    private Optional<Evaluation> evaluerCanicule(
            ForecastSnapshot snapshot) {

        LocalDateTime debut = prochaineHeure(snapshot);
        Map<LocalDate, List<BigDecimal>> temperaturesParJour =
                snapshot.previsions().stream()
                        .filter(p -> previsionValidePourVille(p, snapshot))
                        .filter(p -> p.temperature() != null)
                        .filter(p -> !p.dateHeure().isBefore(debut))
                        .collect(Collectors.groupingBy(
                                p -> p.dateHeure().toLocalDate(),
                                Collectors.mapping(
                                        PrevisionHoraire::temperature,
                                        Collectors.toList())));

        List<DailyMaximum> days = temperaturesParJour.entrySet().stream()
                .map(entry -> new DailyMaximum(
                        entry.getKey(),
                        entry.getValue().size(),
                        entry.getValue().stream()
                                .max(Comparator.naturalOrder())
                                .orElseThrow()))
                .filter(day -> day.hours() >= HEAT_MIN_HOURS_PER_DAY)
                .sorted(Comparator.comparing(DailyMaximum::date))
                .toList();

        boolean completeRunAvailable = false;
        BigDecimal hottestMaximum = null;
        int runLength = 1;
        for (int i = 0; i < days.size(); i++) {
            if (i > 0 && days.get(i).date()
                    .equals(days.get(i - 1).date().plusDays(1))) {
                runLength++;
            } else {
                runLength = 1;
            }

            if (runLength >= heatConsecutiveDays) {
                completeRunAvailable = true;
                boolean hotRun = true;
                BigDecimal runMaximum = BigDecimal.ZERO;
                for (int j = i - heatConsecutiveDays + 1; j <= i; j++) {
                    DailyMaximum day = days.get(j);
                    if (day.maximum().compareTo(heatThresholdC) < 0) {
                        hotRun = false;
                    }
                    runMaximum = runMaximum.max(day.maximum());
                }
                if (hotRun && (hottestMaximum == null
                        || runMaximum.compareTo(hottestMaximum) > 0)) {
                    hottestMaximum = runMaximum;
                }
            }
        }

        if (!completeRunAvailable) {
            return Optional.empty();
        }

        boolean active = hottestMaximum != null;
        return Optional.of(new Evaluation(
                active,
                "HIGH",
                "Canicule prévue",
                active
                        ? "températures maximales jusqu’à "
                        + format(hottestMaximum)
                        + " °C pendant " + heatConsecutiveDays
                        + " jours consécutifs."
                        : ""));
    }

    private Optional<Evaluation> evaluerProbabilitePluie(
            ForecastSnapshot snapshot) {

        LocalDateTime debut = prochaineHeure(snapshot);
        List<PrevisionHoraire> fenetre = new ArrayList<>();

        for (int i = 0; i < rainHorizonHours; i++) {
            LocalDateTime heure = debut.plusHours(i);
            List<PrevisionHoraire> correspondances = snapshot.previsions()
                    .stream()
                    .filter(p -> previsionValidePourVille(p, snapshot))
                    .filter(p -> heure.equals(p.dateHeure()))
                    .toList();

            if (correspondances.size() != 1
                    || correspondances.get(0).probabilitePluie() == null
                    || correspondances.get(0).probabilitePluie() < 0
                    || correspondances.get(0).probabilitePluie() > 100) {
                return Optional.empty();
            }
            fenetre.add(correspondances.get(0));
        }

        int maximum = fenetre.stream()
                .mapToInt(PrevisionHoraire::probabilitePluie)
                .max()
                .orElseThrow();
        boolean active = maximum >= rainProbabilityThreshold;

        return Optional.of(new Evaluation(
                active,
                "MEDIUM",
                "Forte probabilité de pluie",
                active
                        ? "probabilité prévue : " + maximum
                        + " % dans les prochaines " + rainHorizonHours
                        + " heures."
                        : ""));
    }

    private boolean previsionValidePourVille(
            PrevisionHoraire prevision,
            ForecastSnapshot snapshot) {
        return prevision != null
                && prevision.dateHeure() != null
                && snapshot.localisationId().toString()
                .equals(prevision.villeId());
    }

    private LocalDateTime prochaineHeure(ForecastSnapshot snapshot) {
        LocalDateTime heure = LocalDateTime.ofInstant(
                snapshot.actualiseLe(),
                snapshot.fuseau()).truncatedTo(ChronoUnit.HOURS);
        if (LocalDateTime.ofInstant(snapshot.actualiseLe(), snapshot.fuseau())
                .isAfter(heure)) {
            heure = heure.plusHours(1);
        }
        return heure;
    }

    private String nomVille(ForecastSnapshot snapshot) {
        return snapshot.cityName() == null
                || snapshot.cityName().isBlank()
                ? "ville " + snapshot.localisationId()
                : snapshot.cityName().trim();
    }

    private String format(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString();
    }

    private void verifier(ForecastSnapshot snapshot) {
        if (snapshot == null
                || snapshot.localisationId() == null
                || snapshot.localisationId() <= 0
                || snapshot.actualiseLe() == null
                || snapshot.fuseau() == null
                || snapshot.previsions() == null) {
            throw new IllegalArgumentException(
                    "Snapshot de prévisions invalide pour les alertes publiques.");
        }
    }

    private record DailyMaximum(
            LocalDate date,
            int hours,
            BigDecimal maximum) {
    }

    private record Evaluation(
            boolean active,
            String severity,
            String title,
            String message) {
    }
}
