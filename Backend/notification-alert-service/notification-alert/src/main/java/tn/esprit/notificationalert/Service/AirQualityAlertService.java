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
import tn.esprit.notificationalert.event.AirQualityUpdatedEvent;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

@Service
public class AirQualityAlertService {

    private final RegleAlerteRepository regleRepository;
    private final NotificationRepository notificationRepository;
    private final AbonnementAlerteService abonnements;
    private final EmailAlerteService emailAlerteService;
    private final TransactionTemplate transactionCreation;
    private final Duration intervalleRappel;

    public AirQualityAlertService(
            RegleAlerteRepository regleRepository,
            NotificationRepository notificationRepository,
            AbonnementAlerteService abonnements,
            EmailAlerteService emailAlerteService,
            PlatformTransactionManager transactionManager,
            @Value("${app.alertes.rappels.intervalle-secondes:86400}")
            long intervalleSecondes) {

        if (intervalleSecondes <= 0) {
            throw new IllegalArgumentException(
                    "L'intervalle de rappel doit être positif.");
        }

        this.intervalleRappel = Duration.ofSeconds(intervalleSecondes);
        this.regleRepository = regleRepository;
        this.notificationRepository = notificationRepository;
        this.abonnements = abonnements;
        this.emailAlerteService = emailAlerteService;

        this.transactionCreation =
                new TransactionTemplate(transactionManager);

        this.transactionCreation.setPropagationBehavior(
                TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public int traiter(AirQualityUpdatedEvent event) {
        verifierEvenement(event);

        List<RegleAlerte> candidates =
                regleRepository
                        .findAllByLocalisationIdAndActiveTrueAndMesureIn(
                                event.localisationId(),
                                List.of(TypeMesure.AQI, TypeMesure.UV));

        int notificationsCreees = 0;

        for (RegleAlerte candidate : candidates) {
            if (traiterRegle(candidate.getId(), event)) {
                notificationsCreees++;
            }
        }

        return notificationsCreees;
    }

    private boolean traiterRegle(
            UUID regleId,
            AirQualityUpdatedEvent event) {

        Boolean creee = transactionCreation.execute(status -> {
            RegleAlerte regle = regleRepository
                    .verrouillerParId(regleId)
                    .orElse(null);

            if (regle == null
                    || !regle.isActive()
                    || !event.localisationId()
                    .equals(regle.getLocalisationId())
                    || (regle.getMesure() != TypeMesure.AQI
                    && regle.getMesure() != TypeMesure.UV)) {

                return false;
            }

            BigDecimal valeur = extraireValeur(regle, event);

            // Une mesure absente ne réarme pas la règle.
            if (valeur == null) {
                return false;
            }

            Instant observation = event.observeLe()
                    .truncatedTo(ChronoUnit.MICROS);

            boolean evenementDejaTraite = event.eventId()
                    .equals(regle.getDernierEvenementId());

            boolean observationAncienneOuIdentique =
                    regle.getDerniereObservation() != null
                            && !observation.isAfter(
                            regle.getDerniereObservation());

            if (evenementDejaTraite || observationAncienneOuIdentique) {
                return false;
            }

            boolean satisfaite = correspond(regle, valeur);

            boolean premierDeclenchement =
                    satisfaite && !regle.isConditionSatisfaite();

            Instant derniereNotification =
                    regle.getDerniereNotificationObservation();

            boolean rappel = satisfaite
                    && regle.isConditionSatisfaite()
                    && derniereNotification != null
                    && Duration.between(
                            derniereNotification,
                            observation)
                    .compareTo(intervalleRappel) >= 0;

            regle.enregistrerEvaluation(
                    satisfaite,
                    observation,
                    event.eventId());

            if (!satisfaite) {
                regle.rearmer();
                return false;
            }

            // Cas des règles déjà déclenchées avant l'ajout des rappels :
            // démarrer le délai sans envoyer une notification supplémentaire.
            if (!premierDeclenchement && derniereNotification == null) {
                regle.enregistrerNotification(observation);
                return false;
            }

            if (!premierDeclenchement && !rappel) {
                return false;
            }

            TypeNotification type =
                    regle.getMesure() == TypeMesure.AQI
                            ? TypeNotification.ALERTE_AQI
                            : TypeNotification.ALERTE_UV;

            boolean applicationActive = abonnements.estActif(
                    regleId,
                    CanalNotification.APPLICATION);
            boolean courrielActif = abonnements.courrielActif(regleId)
                    .isPresent();

            if (!applicationActive && !courrielActif) {
                regle.enregistrerNotification(observation);
                return false;
            }

            String reference =
                    "aq:" + regle.getId() + ":" + event.eventId();

            if (applicationActive && notificationRepository
                    .findByUtilisateurIdAndTypeAndReferenceId(
                            regle.getCreateurId(),
                            type,
                            reference)
                    .isPresent()) {

                regle.enregistrerNotification(observation);
                return false;
            }

            String contenu = construireMessage(
                    regle,
                    valeur,
                    event,
                    rappel);

            if (applicationActive) {
                notificationRepository.saveAndFlush(
                        new Notification(
                                regle.getCreateurId(),
                                type,
                                contenu,
                                reference));
            }

            if (courrielActif) {
                String sujet = regle.getMesure() == TypeMesure.AQI
                        ? "SkyCast — Alerte qualité de l’air"
                        : "SkyCast — Alerte d’indice UV";
                emailAlerteService.envoyerPourRegle(
                        regleId,
                        sujet,
                        contenu);
            }

            regle.enregistrerNotification(observation);

            return applicationActive || courrielActif;
        });

        return Boolean.TRUE.equals(creee);
    }

    private BigDecimal extraireValeur(
            RegleAlerte regle,
            AirQualityUpdatedEvent event) {

        return switch (regle.getMesure()) {
            case AQI -> event.usAqi() == null
                    ? null
                    : BigDecimal.valueOf(event.usAqi());

            case UV -> event.uvIndex();

            default -> null;
        };
    }

    private boolean correspond(
            RegleAlerte regle,
            BigDecimal valeur) {

        int comparaison = valeur.compareTo(regle.getSeuil());

        return switch (regle.getOperateur()) {
            case SUPERIEUR -> comparaison > 0;
            case SUPERIEUR_OU_EGAL -> comparaison >= 0;
            case INFERIEUR -> comparaison < 0;
            case INFERIEUR_OU_EGAL -> comparaison <= 0;
        };
    }

    private String construireMessage(
            RegleAlerte regle,
            BigDecimal valeur,
            AirQualityUpdatedEvent event,
            boolean rappel) {

        boolean aqi = regle.getMesure() == TypeMesure.AQI;
        String mesure = aqi ? "AQI" : "indice UV";
        String contexte = aqi ? "qualité de l’air" : "UV";

        String message = (rappel ? "Rappel : " : "")
                + "Alerte " + contexte
                + " — ville " + event.localisationId()
                + " : " + mesure + " " + valeur.stripTrailingZeros().toPlainString()
                + ".";

        if (message.length() > 1000) {
            throw new IllegalArgumentException(
                    "Le message dépasse 1000 caractères.");
        }

        return message;
    }

    private void verifierEvenement(AirQualityUpdatedEvent event) {
        if (event == null) {
            throw new IllegalArgumentException(
                    "Événement obligatoire.");
        }

        if (event.eventId() == null
                || event.eventId().isBlank()
                || event.eventId().length() > 200) {

            throw new IllegalArgumentException(
                    "Identifiant d'événement obligatoire, "
                            + "limité à 200 caractères.");
        }

        if (event.localisationId() == null
                || event.localisationId() <= 0) {

            throw new IllegalArgumentException(
                    "Identifiant de localisation invalide.");
        }

        if (event.observeLe() == null) {
            throw new IllegalArgumentException(
                    "Date d'observation obligatoire.");
        }

        if (event.usAqi() == null
                && event.pm25() == null
                && event.pm10() == null
                && event.uvIndex() == null) {

            throw new IllegalArgumentException(
                    "Au moins une mesure doit être présente.");
        }

        if (event.usAqi() != null && event.usAqi() < 0) {
            throw new IllegalArgumentException(
                    "US AQI ne peut pas être négatif.");
        }

        verifierMesure(event.pm25(), "PM2.5");
        verifierMesure(event.pm10(), "PM10");
        verifierMesure(event.uvIndex(), "UV");
    }

    private void verifierMesure(BigDecimal valeur, String nom) {
        if (valeur != null && valeur.signum() < 0) {
            throw new IllegalArgumentException(
                    nom + " ne peut pas être négatif.");
        }
    }
}
