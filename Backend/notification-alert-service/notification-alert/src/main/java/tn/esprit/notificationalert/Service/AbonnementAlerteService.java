package tn.esprit.notificationalert.Service;

import jakarta.persistence.EntityNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.notificationalert.Entity.AbonnementAlerte;
import tn.esprit.notificationalert.Entity.CanalNotification;
import tn.esprit.notificationalert.Entity.RegleAlerte;
import tn.esprit.notificationalert.Repository.AbonnementAlerteRepository;
import tn.esprit.notificationalert.Repository.RegleAlerteRepository;
import tn.esprit.notificationalert.dto.AbonnementAlerteDto;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class AbonnementAlerteService {

    private final AbonnementAlerteRepository abonnements;
    private final RegleAlerteRepository regles;
    private final boolean courrielActive;

    public AbonnementAlerteService(
            AbonnementAlerteRepository abonnements,
            RegleAlerteRepository regles,
            @org.springframework.beans.factory.annotation.Value(
                    "${app.notifications.email.enabled:false}")
            boolean courrielActive) {
        this.abonnements = abonnements;
        this.regles = regles;
        this.courrielActive = courrielActive;
    }

    public List<AbonnementAlerteDto> lister(String createurId) {
        List<AbonnementAlerte> enregistres = abonnements.listerParCreateur(createurId);
        List<AbonnementAlerteDto> resultat = enregistres.stream()
                .filter(AbonnementAlerte::isActive)
                .filter(abonnement -> abonnement.getCanal() != CanalNotification.COURRIEL
                        || (courrielActive
                        && abonnement.getCourrielDestinataire() != null
                        && !abonnement.getCourrielDestinataire().isBlank()))
                .map(AbonnementAlerteDto::depuis)
                .collect(java.util.stream.Collectors.toCollection(ArrayList::new));

        // Compatibility for rules created before subscriptions existed:
        // in-app alerts are enabled by default unless an explicit row disables them.
        Set<UUID> reglesAvecCanalApplication = new HashSet<>();
        for (AbonnementAlerte abonnement : enregistres) {
            if (abonnement.getCanal() == CanalNotification.APPLICATION) {
                reglesAvecCanalApplication.add(abonnement.getRegle().getId());
            }
        }

        for (RegleAlerte regle : regles.findAllByCreateurId(createurId)) {
            if (!reglesAvecCanalApplication.contains(regle.getId())) {
                resultat.add(AbonnementAlerteDto.parDefaut(
                        regle.getId(), CanalNotification.APPLICATION));
            }
        }

        return resultat;
    }

    @Transactional
    public AbonnementAlerteDto changerEtat(
            UUID regleId,
            CanalNotification canal,
            boolean active,
            String createurId,
            String courrielUtilisateur) {

        if (canal == null) {
            throw new IllegalArgumentException("Le canal est obligatoire.");
        }

        if (canal == CanalNotification.COURRIEL
                && active
                && !courrielActive) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "L'envoi de courriels n'est pas configuré.");
        }

        RegleAlerte regle = regles
                .verrouillerParIdEtCreateur(regleId, createurId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Règle introuvable ou inaccessible."));

        AbonnementAlerte abonnement = abonnements
                .findByRegle_IdAndCanal(regleId, canal)
                .orElseGet(() -> new AbonnementAlerte(regle, canal));

        if (canal == CanalNotification.COURRIEL && active) {
            String destinataire = courrielUtilisateur;
            if (destinataire == null || destinataire.isBlank()) {
                destinataire = abonnement.getCourrielDestinataire();
            }
            if (!estCourrielValide(destinataire)) {
                throw new ResponseStatusException(
                        HttpStatus.UNPROCESSABLE_ENTITY,
                        "Aucune adresse e-mail valide n'est présente dans votre session Keycloak.");
            }
            abonnement.setCourrielDestinataire(destinataire.trim());
        }

        abonnement.setActive(active);

        try {
            return AbonnementAlerteDto.depuis(abonnements.saveAndFlush(abonnement));
        } catch (org.springframework.dao.DataIntegrityViolationException exception) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Le canal de cette règle est déjà en cours de modification.",
                    exception);
        }
    }

    public boolean estActif(UUID regleId, CanalNotification canal) {
        return abonnements.findByRegle_IdAndCanal(regleId, canal)
                .map(AbonnementAlerte::isActive)
                // Keep existing in-app behaviour for rules without a stored preference.
                .orElse(canal == CanalNotification.APPLICATION);
    }

    public Optional<String> courrielActif(UUID regleId) {
        if (!courrielActive) {
            return Optional.empty();
        }

        return abonnements.findByRegle_IdAndCanal(
                        regleId,
                        CanalNotification.COURRIEL)
                .filter(AbonnementAlerte::isActive)
                .map(AbonnementAlerte::getCourrielDestinataire)
                .filter(courriel -> courriel != null && !courriel.isBlank());
    }

    @Transactional
    public void supprimer(UUID id, String createurId) {
        AbonnementAlerte abonnement = abonnements
                .findByIdAndRegle_CreateurId(id, createurId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Abonnement introuvable ou inaccessible."));
        abonnement.setActive(false);
        abonnements.save(abonnement);
    }

    private boolean estCourrielValide(String courriel) {
        return courriel != null
                && courriel.length() <= 320
                && courriel.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    }
}
