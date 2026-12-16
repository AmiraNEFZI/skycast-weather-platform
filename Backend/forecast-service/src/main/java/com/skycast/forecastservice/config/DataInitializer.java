package com.skycast.forecastservice.config;

import com.skycast.forecastservice.document.*;
import com.skycast.forecastservice.enums.*;
import com.skycast.forecastservice.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final PrevisionHoraireRepository horaireRepo;
    private final PrevisionQuotidienneRepository quotidienneRepo;
    private final ActivitePlanifieeRepository activiteRepo;
    private final ConfigurationSynchronisationRepository configRepo;

    @Override
    public void run(String... args) {

        // Always reseed hourly forecasts with current future timestamps
        // (past ones are cleaned up by the nightly scheduler)
        if (configRepo.count() > 0 && horaireRepo.count() > 0) {
            log.info("[MS3] Database already initialized – skipping.");
            return;
        }

        // If configs exist but horaires are gone (cleaned up), just reseed horaires
        if (configRepo.count() > 0 && horaireRepo.count() == 0) {
            log.info("[MS3] Re-seeding hourly forecasts with current timestamps...");
            String tunis  = "ville-tunis";
            String paris  = "ville-paris";
            String london = "ville-london";
            LocalDateTime base = LocalDateTime.now().plusHours(1).withMinute(0).withSecond(0).withNano(0);
            seedHoraires(tunis, paris, london, base);
            log.info("[MS3] Hourly forecasts re-seeded.");
            return;
        }

        log.info("[MS3] Initializing database with sample data...");

        // ── Villes ────────────────────────────────────────────────────────────
        String tunis   = "ville-tunis";
        String paris   = "ville-paris";
        String london  = "ville-london";

        LocalDateTime now = LocalDateTime.now();
        LocalDate today   = LocalDate.now();

        // ── ConfigurationSynchronisation ──────────────────────────────────────
        configRepo.saveAll(List.of(
            ConfigurationSynchronisation.builder()
                .villeId(tunis).active(true).frequenceHeures(3).joursPrevision(7)
                .derniereSynchro(now.minusHours(1)).statutDerniereSynchro("SUCCES")
                .modifiePar("admin-1").build(),

            ConfigurationSynchronisation.builder()
                .villeId(paris).active(true).frequenceHeures(6).joursPrevision(5)
                .derniereSynchro(now.minusHours(2)).statutDerniereSynchro("SUCCES")
                .modifiePar("admin-1").build(),

            ConfigurationSynchronisation.builder()
                .villeId(london).active(false).frequenceHeures(12).joursPrevision(3)
                .derniereSynchro(now.minusHours(5)).statutDerniereSynchro("ECHEC")
                .modifiePar("admin-2").build()
        ));

        // ── PrevisionHoraire – use future timestamps so the nightly cleaner never removes them ──
        LocalDateTime base = now.plusHours(1).withMinute(0).withSecond(0).withNano(0);
        seedHoraires(tunis, paris, london, base);

        // ── PrevisionQuotidienne ──────────────────────────────────────────────
        quotidienneRepo.saveAll(List.of(
            buildQuotidienne(tunis, today,         18.0, 34.0, ConditionMeteo.ENSOLEILLE),
            buildQuotidienne(tunis, today.plusDays(1), 20.0, 36.0, ConditionMeteo.ENSOLEILLE),
            buildQuotidienne(tunis, today.plusDays(2), 17.0, 28.0, ConditionMeteo.PLUIE),
            buildQuotidienne(tunis, today.plusDays(3), 19.0, 31.0, ConditionMeteo.ENSOLEILLE),
            buildQuotidienne(tunis, today.plusDays(4), 21.0, 35.0, ConditionMeteo.ENSOLEILLE),
            buildQuotidienne(tunis, today.plusDays(5), 16.0, 25.0, ConditionMeteo.PLUIE),
            buildQuotidienne(tunis, today.plusDays(6), 18.0, 29.0, ConditionMeteo.ENSOLEILLE),

            buildQuotidienne(paris, today,         8.0,  15.0, ConditionMeteo.PLUIE),
            buildQuotidienne(paris, today.plusDays(1), 9.0,  17.0, ConditionMeteo.ENSOLEILLE),
            buildQuotidienne(paris, today.plusDays(2), 7.0,  14.0, ConditionMeteo.PLUIE),
            buildQuotidienne(paris, today.plusDays(3), 10.0, 18.0, ConditionMeteo.ENSOLEILLE),

            buildQuotidienne(london, today,         6.0,  11.0, ConditionMeteo.PLUIE),
            buildQuotidienne(london, today.plusDays(1), 7.0,  13.0, ConditionMeteo.PLUIE),
            buildQuotidienne(london, today.plusDays(2), 8.0,  14.0, ConditionMeteo.ENSOLEILLE)
        ));

        // ── ActivitePlanifiee ─────────────────────────────────────────────────
        activiteRepo.saveAll(List.of(
            buildActivite(tunis, "user-1", "Randonnée Sidi Bou Said",
                TypeActivite.RANDONNEE, today.plusDays(1),
                VerdictActivite.A_SURVEILLER, "Chaleur élevée prévue (36.0 °C) – hydratation conseillée.",
                "Départ à 7h pour éviter la chaleur"),

            buildActivite(tunis, "user-1", "Plage La Marsa",
                TypeActivite.PLAGE, today.plusDays(3),
                VerdictActivite.FAVORABLE, "Conditions météo favorables pour votre activité.",
                null),

            buildActivite(paris, "user-2", "Pique-nique Champs de Mars",
                TypeActivite.PIQUE_NIQUE, today.plusDays(1),
                VerdictActivite.DEFAVORABLE, "Pluie prévue ce jour – activité déconseillée.",
                "Reporter si pluie confirmée"),

            buildActivite(paris, "user-2", "Sport Bois de Boulogne",
                TypeActivite.SPORT_EXTERIEUR, today.plusDays(2),
                VerdictActivite.FAVORABLE, "Conditions météo favorables pour votre activité.",
                null),

            buildActivite(london, "user-3", "Randonnée Hyde Park",
                TypeActivite.RANDONNEE, today.plusDays(2),
                VerdictActivite.DEFAVORABLE, "Pluie prévue ce jour – activité déconseillée.",
                "Prévoir imperméable"),

            buildActivite(tunis, "user-3", "Sport Lac de Tunis",
                TypeActivite.SPORT_EXTERIEUR, today.plusDays(4),
                VerdictActivite.A_SURVEILLER, "Chaleur élevée prévue (35.0 °C) – hydratation conseillée.",
                null)
        ));

        log.info("[MS3] Sample data inserted: 3 configs, 13 hourly, 14 daily, 6 activities.");
    }

    private void seedHoraires(String tunis, String paris, String london, LocalDateTime base) {
        // 24 future hourly forecasts per city (base+1h, base+2h ... base+24h)
        List<PrevisionHoraire> list = new java.util.ArrayList<>();
        double[] tunisTemps  = {24, 26, 28, 31, 33, 32, 30, 29, 27, 25, 23, 22, 23, 25, 27, 30, 31, 29, 27, 25, 23, 22, 21, 22};
        int[]    tunisProb   = {5,  5,  10, 10, 15, 20, 25, 40, 55, 60, 50, 40, 30, 20, 15, 10, 10, 10, 10, 10, 5,  5,  5,  5 };
        double[] parisTemps  = {12, 11, 11, 10, 10, 11, 12, 13, 14, 15, 15, 16, 15, 14, 13, 12, 11, 11, 10, 10, 10, 10, 10, 11};
        int[]    parisProb   = {65, 70, 72, 70, 65, 55, 40, 30, 25, 20, 20, 25, 30, 35, 40, 50, 60, 65, 68, 70, 68, 65, 60, 58};
        double[] londonTemps = {9,  8,  8,  7,  7,  8,  9,  10, 11, 11, 11, 11, 10, 10, 9,  9,  9,  8,  8,  8,  8,  8,  8,  9 };
        int[]    londonProb  = {80, 82, 85, 85, 82, 78, 72, 65, 55, 50, 50, 52, 55, 60, 65, 70, 75, 78, 80, 80, 78, 75, 72, 70};

        for (int i = 0; i < 24; i++) {
            LocalDateTime t = base.plusHours(i);
            list.add(buildHoraire(tunis,  t, tunisTemps[i],  tunisProb[i],  tunisProb[i]  >= 50 ? ConditionMeteo.PLUIE : ConditionMeteo.ENSOLEILLE));
            list.add(buildHoraire(paris,  t, parisTemps[i],  parisProb[i],  parisProb[i]  >= 50 ? ConditionMeteo.PLUIE : ConditionMeteo.ENSOLEILLE));
            list.add(buildHoraire(london, t, londonTemps[i], londonProb[i], londonProb[i] >= 50 ? ConditionMeteo.PLUIE : ConditionMeteo.ENSOLEILLE));
        }
        // Use upsert-style: only save if not already there
        list.forEach(h -> {
            if (!horaireRepo.existsByVilleIdAndDateHeure(h.getVilleId(), h.getDateHeure())) {
                horaireRepo.save(h);
            }
        });
    }

    private PrevisionHoraire buildHoraire(String villeId, LocalDateTime dateHeure,
                                           Double temp, Integer prob, ConditionMeteo cond) {
        return PrevisionHoraire.builder()
                .villeId(villeId).dateHeure(dateHeure).temperature(temp)
                .probabilitePluie(prob).condition(cond)
                .source(SourcePrevision.OPEN_METEO)
                .modifieLe(LocalDateTime.now()).build();
    }

    private PrevisionQuotidienne buildQuotidienne(String villeId, LocalDate date,
                                                   Double min, Double max, ConditionMeteo cond) {
        return PrevisionQuotidienne.builder()
                .villeId(villeId).date(date).temperatureMin(min).temperatureMax(max)
                .condition(cond).source(SourcePrevision.OPEN_METEO)
                .modifieLe(LocalDateTime.now()).build();
    }

    private ActivitePlanifiee buildActivite(String villeId, String auteurId, String titre,
                                             TypeActivite type, LocalDate date,
                                             VerdictActivite verdict, String resume, String commentaire) {
        return ActivitePlanifiee.builder()
                .villeId(villeId).auteurId(auteurId).titre(titre).typeActivite(type)
                .dateActivite(date).verdict(verdict).resume(resume).commentaire(commentaire)
                .creeLe(LocalDateTime.now()).modifieLe(LocalDateTime.now()).build();
    }
}
