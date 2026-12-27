package tn.esprit.notificationalert.Service;

import jakarta.persistence.EntityNotFoundException;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import tn.esprit.notificationalert.Entity.Notification;
import tn.esprit.notificationalert.Entity.enums.TypeNotification;
import tn.esprit.notificationalert.Repository.NotificationRepository;
import tn.esprit.notificationalert.event.ReserveLowEvent;
import tn.esprit.notificationalert.event.RestrictionPublishedEvent;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class NotificationService {

    private static final String CONTRAINTE_UNICITE =
            "uk_notification_utilisateur_type_reference";

    private final NotificationRepository repository;
    private final TransactionTemplate transactionCreation;

    public NotificationService(
            NotificationRepository repository,
            PlatformTransactionManager transactionManager) {

        this.repository = repository;

        this.transactionCreation =
                new TransactionTemplate(transactionManager);

        this.transactionCreation.setPropagationBehavior(
                TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public Notification creerPourFavori(
            String utilisateurId,
            String favoriteId,
            String cityName) {

        verifierUtilisateur(utilisateurId);

        if (estVide(favoriteId)) {
            throw new IllegalArgumentException(
                    "Identifiant du favori obligatoire.");
        }

        if (estVide(cityName)) {
            throw new IllegalArgumentException(
                    "Nom de la ville obligatoire.");
        }

        return creerUneFois(
                utilisateurId,
                TypeNotification.FAVORI_AJOUTE,
                cityName + " a été ajoutée à vos favoris.",
                favoriteId);
    }

    public Notification creerPourReserveBasse(ReserveLowEvent event) {
        verifierReserveBasse(event);

        String referenceId = "reserve:"
                + event.parcelleId()
                + ":" + event.date()
                + ":" + event.occurredAt();

        String message = "La réserve d'eau de la parcelle « "
                + event.nomParcelle()
                + " » est basse : "
                + event.reserveMm().toPlainString()
                + " mm, pour un seuil de "
                + event.seuilMm().toPlainString()
                + " mm. Taux de remplissage : "
                + event.tauxRemplissage()
                + " %. Date du bilan : "
                + event.date()
                + ".";

        return creerUneFois(
                event.userId(),
                TypeNotification.RESERVE_EAU_BASSE,
                message,
                referenceId);
    }

    public int creerPourRestriction(RestrictionPublishedEvent event) {
        verifierRestriction(event);

        // Un même utilisateur présent plusieurs fois
        // dans le message n'est traité qu'une fois.
        Set<String> destinataires =
                new LinkedHashSet<>(event.userIds());

        String referenceId = "restriction:"
                + event.restrictionId()
                + ":" + event.occurredAt();

        String message = "Une restriction d'irrigation concerne "
                + event.villeNom()
                + " du "
                + event.dateDebut()
                + " au "
                + event.dateFin()
                + ". Motif : "
                + event.motif();

        // Vérifier avant de commencer les insertions.
        verifierMessage(message);

        for (String utilisateurId : destinataires) {
            creerUneFois(
                    utilisateurId,
                    TypeNotification.RESTRICTION_IRRIGATION,
                    message,
                    referenceId);
        }

        // Nombre de destinataires traités, pas nécessairement
        // de nouvelles lignes : certains peuvent déjà être notifiés.
        return destinataires.size();
    }

    private Notification creerUneFois(
            String utilisateurId,
            TypeNotification type,
            String message,
            String referenceId) {

        verifierMessage(message);

        try {
            return transactionCreation.execute(status ->
                    repository
                            .findByUtilisateurIdAndTypeAndReferenceId(
                                    utilisateurId,
                                    type,
                                    referenceId)
                            .orElseGet(() ->
                                    repository.saveAndFlush(
                                            new Notification(
                                                    utilisateurId,
                                                    type,
                                                    message,
                                                    referenceId)))
            );

        } catch (DataIntegrityViolationException exception) {
            if (!estDoublonNotification(exception)) {
                throw exception;
            }

            // La transaction échouée est annulée.
            // Une nouvelle transaction relit la ligne existante.
            return transactionCreation.execute(status ->
                    repository
                            .findByUtilisateurIdAndTypeAndReferenceId(
                                    utilisateurId,
                                    type,
                                    referenceId)
                            .orElseThrow(() -> exception)
            );
        }
    }

    @Transactional(readOnly = true)
    public List<Notification> lister(String utilisateurId) {
        verifierUtilisateur(utilisateurId);

        return repository
                .findAllByUtilisateurIdOrderByDateCreationDesc(
                        utilisateurId);
    }

    @Transactional(readOnly = true)
    public Notification consulter(
            UUID notificationId,
            String utilisateurId) {

        verifierUtilisateur(utilisateurId);

        if (notificationId == null) {
            throw new IllegalArgumentException(
                    "Identifiant de notification obligatoire.");
        }

        return repository
                .findByIdAndUtilisateurId(
                        notificationId,
                        utilisateurId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Notification introuvable ou inaccessible."));
    }

    @Transactional(readOnly = true)
    public long compterNonLues(String utilisateurId) {
        verifierUtilisateur(utilisateurId);

        return repository.countByUtilisateurIdAndLueFalse(
                utilisateurId);
    }

    @Transactional
    public Notification marquerCommeLue(
            UUID notificationId,
            String utilisateurId) {

        Notification notification =
                consulter(notificationId, utilisateurId);

        notification.marquerCommeLue();

        return notification;
    }

    private void verifierReserveBasse(ReserveLowEvent event) {
        if (event == null) {
            throw new IllegalArgumentException(
                    "Événement réserve basse obligatoire.");
        }

        verifierUtilisateur(event.userId());

        if (event.parcelleId() == null || event.parcelleId() <= 0) {
            throw new IllegalArgumentException(
                    "Identifiant de parcelle invalide.");
        }

        if (estVide(event.nomParcelle())) {
            throw new IllegalArgumentException(
                    "Nom de parcelle obligatoire.");
        }

        if (event.reserveMm() == null
                || event.seuilMm() == null
                || event.reserveMm().signum() < 0
                || event.seuilMm().signum() < 0) {
            throw new IllegalArgumentException(
                    "Réserve et seuil obligatoires et non négatifs.");
        }

        if (event.tauxRemplissage() == null
                || event.tauxRemplissage() < 0
                || event.tauxRemplissage() > 100) {
            throw new IllegalArgumentException(
                    "Taux de remplissage obligatoire, entre 0 et 100.");
        }

        if (event.date() == null || event.occurredAt() == null) {
            throw new IllegalArgumentException(
                    "Date du bilan et date de l'événement obligatoires.");
        }
    }

    private void verifierRestriction(RestrictionPublishedEvent event) {
        if (event == null) {
            throw new IllegalArgumentException(
                    "Événement restriction obligatoire.");
        }

        if (event.restrictionId() == null
                || event.restrictionId() <= 0) {
            throw new IllegalArgumentException(
                    "Identifiant de restriction invalide.");
        }

        if (estVide(event.villeId()) || estVide(event.villeNom())) {
            throw new IllegalArgumentException(
                    "Identifiant et nom de ville obligatoires.");
        }

        if (event.dateDebut() == null || event.dateFin() == null) {
            throw new IllegalArgumentException(
                    "Dates de restriction obligatoires.");
        }

        if (event.dateFin().isBefore(event.dateDebut())) {
            throw new IllegalArgumentException(
                    "La date de fin précède la date de début.");
        }

        if (estVide(event.motif())) {
            throw new IllegalArgumentException(
                    "Motif de restriction obligatoire.");
        }

        if (event.occurredAt() == null) {
            throw new IllegalArgumentException(
                    "Date de l'événement obligatoire.");
        }

        if (event.userIds() == null) {
            throw new IllegalArgumentException(
                    "Liste des destinataires obligatoire.");
        }

        // Valider tous les destinataires avant les insertions.
        for (String utilisateurId : event.userIds()) {
            verifierUtilisateur(utilisateurId);
        }
    }

    private void verifierMessage(String message) {
        if (estVide(message) || message.length() > 1000) {
            throw new IllegalArgumentException(
                    "Message obligatoire, limité à 1000 caractères.");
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

    private void verifierUtilisateur(String utilisateurId) {
        if (estVide(utilisateurId)) {
            throw new IllegalArgumentException(
                    "Identifiant utilisateur obligatoire.");
        }
    }

    private boolean estVide(String valeur) {
        return valeur == null || valeur.isBlank();
    }
}