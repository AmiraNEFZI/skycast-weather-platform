package tn.esprit.notificationalert.Service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import tn.esprit.notificationalert.Entity.Notification;
import tn.esprit.notificationalert.Entity.CanalNotification;
import tn.esprit.notificationalert.Entity.RegleAlerte;
import tn.esprit.notificationalert.Entity.enums.TypeMesure;
import tn.esprit.notificationalert.Entity.enums.TypeNotification;
import tn.esprit.notificationalert.Repository.NotificationRepository;
import tn.esprit.notificationalert.Repository.RegleAlerteRepository;
import tn.esprit.notificationalert.forecast.EvaluationPrevision;
import tn.esprit.notificationalert.forecast.ForecastSnapshot;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static tn.esprit.notificationalert.forecast.EvaluationPrevision.Etat.*;

@Service
public class ForecastAlertService {

    private final RegleAlerteRepository regles;
    private final NotificationRepository notifications;
    private final ForecastRuleEvaluator evaluator;
    private final AbonnementAlerteService abonnements;
    private final EmailAlerteService emailAlerteService;
    private final TransactionTemplate transaction;
    private final Duration intervalleRappel;

    public ForecastAlertService(
            RegleAlerteRepository regles,
            NotificationRepository notifications,
            ForecastRuleEvaluator evaluator,
            AbonnementAlerteService abonnements,
            EmailAlerteService emailAlerteService,
            PlatformTransactionManager transactionManager,
            @Value("${app.alertes.rappels.intervalle-secondes:86400}")
            long intervalleSecondes) {

        if (intervalleSecondes <= 0) {
            throw new IllegalArgumentException(
                    "Intervalle de rappel invalide.");
        }

        this.regles = regles;
        this.notifications = notifications;
        this.evaluator = evaluator;
        this.abonnements = abonnements;
        this.emailAlerteService = emailAlerteService;
        this.intervalleRappel =
                Duration.ofSeconds(intervalleSecondes);

        this.transaction =
                new TransactionTemplate(transactionManager);

        this.transaction.setPropagationBehavior(
                TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public int traiter(ForecastSnapshot snapshot) {
        verifier(snapshot);

        int nombre = 0;

        var candidates =
                regles.findAllByLocalisationIdAndActiveTrueAndMesureIn(
                        snapshot.localisationId(),
                        List.of(
                                TypeMesure.TEMPERATURE,
                                TypeMesure.PROBABILITE_PLUIE));

        for (RegleAlerte candidate : candidates) {
            Boolean creee = transaction.execute(status ->
                    traiterRegle(candidate.getId(), snapshot));

            if (Boolean.TRUE.equals(creee)) {
                nombre++;
            }
        }

        return nombre;
    }

    private boolean traiterRegle(
            UUID id,
            ForecastSnapshot snapshot) {

        RegleAlerte regle =
                regles.verrouillerParId(id).orElse(null);

        if (regle == null
                || !regle.isActive()
                || !snapshot.localisationId()
                .equals(regle.getLocalisationId())
                || (regle.getMesure() != TypeMesure.TEMPERATURE
                && regle.getMesure() != TypeMesure.PROBABILITE_PLUIE)) {

            return false;
        }

        Instant actualisation = snapshot.actualiseLe()
                .truncatedTo(ChronoUnit.MICROS);

        if (snapshot.identifiant()
                .equals(regle.getDernierEvenementId())
                || (regle.getDerniereObservation() != null
                && !actualisation.isAfter(
                regle.getDerniereObservation()))) {

            return false;
        }

        LocalDateTime debut = LocalDateTime.ofInstant(
                actualisation,
                snapshot.fuseau());

        EvaluationPrevision evaluation = evaluator.evaluer(
                regle,
                snapshot.previsions(),
                debut);

        if (evaluation.etat() == INDETERMINEE) {
            // Préserver l'état et empêcher un snapshot plus ancien
            // de modifier la règle ensuite.
            regle.enregistrerEvaluation(
                    regle.isConditionSatisfaite(),
                    actualisation,
                    snapshot.identifiant());

            return false;
        }

        boolean satisfaite =
                evaluation.etat() == SATISFAITE;

        boolean premierDeclenchement =
                satisfaite && !regle.isConditionSatisfaite();

        Instant derniereNotification =
                regle.getDerniereNotificationObservation();

        boolean rappel =
                satisfaite
                        && regle.isConditionSatisfaite()
                        && derniereNotification != null
                        && Duration.between(
                                derniereNotification,
                                actualisation)
                        .compareTo(intervalleRappel) >= 0;

        regle.enregistrerEvaluation(
                satisfaite,
                actualisation,
                snapshot.identifiant());

        if (!satisfaite) {
            regle.rearmer();
            return false;
        }

        if (!premierDeclenchement && derniereNotification == null) {
            regle.enregistrerNotification(actualisation);
            return false;
        }

        if (!premierDeclenchement && !rappel) {
            return false;
        }

        TypeNotification type =
                regle.getMesure() == TypeMesure.TEMPERATURE
                        ? TypeNotification.ALERTE_TEMPERATURE
                        : TypeNotification.ALERTE_PROBABILITE_PLUIE;

        boolean applicationActive =
                abonnements.estActif(id, CanalNotification.APPLICATION);
        boolean courrielActif = abonnements.courrielActif(id).isPresent();

        if (!applicationActive && !courrielActif) {
            regle.enregistrerNotification(actualisation);
            return false;
        }

        String reference =
                "forecast:" + id + ":" + snapshot.identifiant();

        if (applicationActive && notifications
                .findByUtilisateurIdAndTypeAndReferenceId(
                        regle.getCreateurId(),
                        type,
                        reference)
                .isPresent()) {

            regle.enregistrerNotification(actualisation);
            return false;
        }

        String contenu = message(
                regle,
                evaluation,
                rappel);

        if (applicationActive) {
            notifications.saveAndFlush(
                    new Notification(
                            regle.getCreateurId(),
                            type,
                            contenu,
                            reference));
        }

        if (courrielActif) {
            String sujet = regle.getMesure() == TypeMesure.TEMPERATURE
                    ? "SkyCast — Alerte de température"
                    : "SkyCast — Alerte de pluie";
            emailAlerteService.envoyerPourRegle(id, sujet, contenu);
        }

        regle.enregistrerNotification(actualisation);

        return applicationActive || courrielActif;
    }

    private String message(
            RegleAlerte regle,
            EvaluationPrevision evaluation,
            boolean rappel) {

        boolean temperature = regle.getMesure() == TypeMesure.TEMPERATURE;
        String unite = temperature ? "°C" : "%";
        String valeur = evaluation.valeur().stripTrailingZeros().toPlainString();

        String texte = (rappel ? "Rappel : " : "")
                + "Alerte " + (temperature ? "température" : "pluie")
                + " — ville " + regle.getLocalisationId()
                + " : " + valeur + " " + unite
                + (temperature ? " prévus." : " de probabilité prévue.");

        if (texte.length() > 1000) {
            throw new IllegalArgumentException(
                    "Message trop long.");
        }

        return texte;
    }

    private void verifier(ForecastSnapshot snapshot) {
        if (snapshot == null
                || snapshot.identifiant() == null
                || snapshot.identifiant().isBlank()
                || snapshot.identifiant().length() > 200
                || snapshot.localisationId() == null
                || snapshot.localisationId() <= 0
                || snapshot.actualiseLe() == null
                || snapshot.fuseau() == null
                || snapshot.previsions() == null) {

            throw new IllegalArgumentException(
                    "Snapshot de prévisions invalide.");
        }
    }
}
