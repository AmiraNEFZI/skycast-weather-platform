package tn.esprit.notificationalert.forecast;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import tn.esprit.notificationalert.event.PrevisionsActualiseesEvent;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Component
@Profile("forecast-fixtures")
public class LocalForecastSnapshotProvider implements ForecastSnapshotProvider {

    private static final Logger log =
            LoggerFactory.getLogger(
                    LocalForecastSnapshotProvider.class);

    private final List<PrevisionHoraire> modele;
    private final LocalDateTime premiereHeure;
    private final ZoneId fuseau;

    public LocalForecastSnapshotProvider(
            @Value("classpath:forecast-fixtures/horaires-ville-1.json")
            Resource fichier,
            @Value("${app.forecast.fixtures.zone:UTC}")
            String zone) throws IOException {

        this.fuseau = ZoneId.of(zone);

        try (InputStream input = fichier.getInputStream()) {
            this.modele = List.copyOf(
                    JsonMapper.builder()
                            .build()
                            .readValue(
                                    input,
                                    new TypeReference<
                                            List<PrevisionHoraire>>() {}));
        }

        if (modele.isEmpty()
                || modele.stream().anyMatch(p ->
                !"1".equals(p.villeId())
                        || p.dateHeure() == null)) {

            throw new IllegalStateException(
                    "Fixture invalide pour la ville 1.");
        }

        this.premiereHeure = modele.stream()
                .map(PrevisionHoraire::dateHeure)
                .min(LocalDateTime::compareTo)
                .orElseThrow();

        log.warn(
                "MODE FIXTURES : données synthétiques, "
                        + "ville 1, fuseau {}.",
                fuseau);
    }

    @Override
    public ForecastSnapshot charger(
            PrevisionsActualiseesEvent event) {

        verifier(event);

        long villeId = Long.parseLong(event.villeId());

        if (villeId != 1L) {
            throw new IllegalArgumentException(
                    "Cette fixture ne couvre que la ville 1.");
        }

        LocalDateTime synchroniseLeLocal = event.synchroniseLe()
                .atZone(fuseau)
                .toLocalDateTime();

        LocalDateTime debut = synchroniseLeLocal
                .truncatedTo(ChronoUnit.HOURS);

        if (synchroniseLeLocal.isAfter(debut)) {
            debut = debut.plusHours(1);
        }

        Duration decalage =
                Duration.between(premiereHeure, debut);

        Instant actualiseLe = event.synchroniseLe();

        List<PrevisionHoraire> heures =
                event.nombrePrevisionsHoraires() == 0
                        ? List.of()
                        : modele.stream()
                        .map(p -> new PrevisionHoraire(
                                p.id(),
                                p.villeId(),
                                p.dateHeure().plus(decalage),
                                p.temperature(),
                                p.probabilitePluie(),
                                p.condition(),
                                p.source(),
                                p.modifiePar(),
                                synchroniseLeLocal))
                        .toList();

        String identifiant =
                "previsions:" + villeId + ":" + actualiseLe;

        return new ForecastSnapshot(
                identifiant,
                villeId,
                event.cityName(),
                actualiseLe,
                fuseau,
                heures);
    }

    private void verifier(PrevisionsActualiseesEvent event) {
        if (event == null
                || event.villeId() == null
                || !event.villeId().matches("[1-9][0-9]*")
                || event.synchroniseLe() == null
                || event.nombrePrevisionsHoraires() == null
                || event.nombrePrevisionsHoraires() < 0
                || event.nombrePrevisionsQuotidiennes() == null
                || event.nombrePrevisionsQuotidiennes() < 0) {

            throw new IllegalArgumentException(
                    "Événement previsions.actualisees invalide.");
        }
    }
}
