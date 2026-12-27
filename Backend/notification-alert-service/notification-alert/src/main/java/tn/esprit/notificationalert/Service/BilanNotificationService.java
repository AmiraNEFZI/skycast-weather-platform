package tn.esprit.notificationalert.Service;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import tn.esprit.notificationalert.Entity.Notification;
import tn.esprit.notificationalert.Entity.enums.TypeNotification;
import tn.esprit.notificationalert.Repository.NotificationRepository;
import tn.esprit.notificationalert.event.BilanComputedEvent;

import java.math.BigDecimal;

@Service
public class BilanNotificationService {

    private static final String CONTRAINTE_UNICITE =
            "uk_notification_utilisateur_type_reference";

    private static final TypeNotification TYPE =
            TypeNotification.BILAN_IRRIGATION_CALCULE;

    private final NotificationRepository repository;
    private final TransactionTemplate transactionCreation;

    public BilanNotificationService(
            NotificationRepository repository,
            PlatformTransactionManager transactionManager) {

        this.repository = repository;

        this.transactionCreation =
                new TransactionTemplate(transactionManager);

        this.transactionCreation.setPropagationBehavior(
                TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public Notification creerPourBilan(BilanComputedEvent event) {
        verifierEvenement(event);

        String referenceId = "bilan:"
                + event.parcelleId()
                + ":" + event.date()
                + ":" + event.occurredAt();

        String message = "Le bilan hydrique du "
                + event.date()
                + " de la parcelle "
                + event.parcelleId()
                + " à "
                + event.villeNom()
                + " est disponible. Culture : "
                + event.culture()
                + ". Pluie : "
                + event.pluieMm().toPlainString()
                + " mm. Irrigation : "
                + event.irrigationMm().toPlainString()
                + " mm. Réserve : "
                + event.reserveMm().toPlainString()
                + " mm. Taux de remplissage : "
                + event.tauxRemplissage()
                + " %.";

        if (message.length() > 1000) {
            throw new IllegalArgumentException(
                    "Le message dépasse 1000 caractères.");
        }

        try {
            return transactionCreation.execute(status ->
                    repository
                            .findByUtilisateurIdAndTypeAndReferenceId(
                                    event.userId(),
                                    TYPE,
                                    referenceId)
                            .orElseGet(() ->
                                    repository.saveAndFlush(
                                            new Notification(
                                                    event.userId(),
                                                    TYPE,
                                                    message,
                                                    referenceId)))
            );

        } catch (DataIntegrityViolationException exception) {
            if (!estDoublonNotification(exception)) {
                throw exception;
            }

            return transactionCreation.execute(status ->
                    repository
                            .findByUtilisateurIdAndTypeAndReferenceId(
                                    event.userId(),
                                    TYPE,
                                    referenceId)
                            .orElseThrow(() -> exception)
            );
        }
    }

    private void verifierEvenement(BilanComputedEvent event) {
        if (event == null) {
            throw new IllegalArgumentException(
                    "Événement bilan obligatoire.");
        }

        if (event.parcelleId() == null || event.parcelleId() <= 0) {
            throw new IllegalArgumentException(
                    "Identifiant de parcelle invalide.");
        }

        if (estVide(event.userId())
                || estVide(event.villeId())
                || estVide(event.villeNom())
                || estVide(event.culture())) {
            throw new IllegalArgumentException(
                    "Utilisateur, ville et culture obligatoires.");
        }

        if (event.date() == null || event.occurredAt() == null) {
            throw new IllegalArgumentException(
                    "Date du bilan et date de l'événement obligatoires.");
        }

        verifierMesure(event.et0Mm(), "et0Mm");
        verifierMesure(event.pluieMm(), "pluieMm");
        verifierMesure(event.etcMm(), "etcMm");
        verifierMesure(event.irrigationMm(), "irrigationMm");
        verifierMesure(event.reserveMm(), "reserveMm");

        if (event.tauxRemplissage() == null
                || event.tauxRemplissage() < 0
                || event.tauxRemplissage() > 100) {
            throw new IllegalArgumentException(
                    "Taux de remplissage obligatoire, entre 0 et 100.");
        }
    }

    private void verifierMesure(BigDecimal valeur, String champ) {
        if (valeur == null || valeur.signum() < 0) {
            throw new IllegalArgumentException(
                    champ + " doit être présent et non négatif.");
        }
    }

    private boolean estDoublonNotification(
            DataIntegrityViolationException exception) {

        Throwable cause = exception;

        while (cause != null) {
            if (cause instanceof ConstraintViolationException violation) {
                return CONTRAINTE_UNICITE.equals(
                        violation.getConstraintName());
            }

            cause = cause.getCause();
        }

        return false;
    }

    private boolean estVide(String valeur) {
        return valeur == null || valeur.isBlank();
    }
}