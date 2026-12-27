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
import java.util.Set;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class AbonnementAlerteService {

    private final AbonnementAlerteRepository abonnements;
    private final RegleAlerteRepository regles;

    public AbonnementAlerteService(
            AbonnementAlerteRepository abonnements,
            RegleAlerteRepository regles) {
        this.abonnements = abonnements;
        this.regles = regles;
    }

    public List<AbonnementAlerteDto> lister(String createurId) {
        List<AbonnementAlerte> enregistres = abonnements.listerParCreateur(createurId);
        List<AbonnementAlerteDto> resultat = enregistres.stream()
                .filter(AbonnementAlerte::isActive)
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
            String createurId) {

        if (canal == null) {
            throw new IllegalArgumentException("Le canal est obligatoire.");
        }

        RegleAlerte regle = regles
                .verrouillerParIdEtCreateur(regleId, createurId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Règle introuvable ou inaccessible."));

        AbonnementAlerte abonnement = abonnements
                .findByRegle_IdAndCanal(regleId, canal)
                .orElseGet(() -> new AbonnementAlerte(regle, canal));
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

    @Transactional
    public void supprimer(UUID id, String createurId) {
        AbonnementAlerte abonnement = abonnements
                .findByIdAndRegle_CreateurId(id, createurId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Abonnement introuvable ou inaccessible."));
        abonnement.setActive(false);
        abonnements.save(abonnement);
    }
}
