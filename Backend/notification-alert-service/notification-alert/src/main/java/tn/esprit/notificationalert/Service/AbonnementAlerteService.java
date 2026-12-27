package tn.esprit.notificationalert.Service;

import jakarta.persistence.EntityNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.notificationalert.Entity.AbonnementAlerte;
import tn.esprit.notificationalert.Entity.CanalNotification;
import tn.esprit.notificationalert.Entity.RegleAlerte;
import tn.esprit.notificationalert.Repository.AbonnementAlerteRepository;
import tn.esprit.notificationalert.Repository.RegleAlerteRepository;
import tn.esprit.notificationalert.dto.AbonnementAlerteDto;

import java.util.List;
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
        return abonnements
                .listerParCreateur(createurId)
                .stream()
                .map(AbonnementAlerteDto::depuis)
                .toList();
    }

    @Transactional
    public AbonnementAlerteDto creer(
            UUID regleId,
            CanalNotification canal,
            String createurId) {

        if (canal == null) {
            throw new IllegalArgumentException("Le canal est obligatoire.");
        }

        RegleAlerte regle = regles
                .verrouillerParIdEtCreateur(regleId, createurId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Règle introuvable ou inaccessible."));

        if (abonnements.existsByRegle_IdAndCanal(regleId, canal)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cette règle est déjà abonnée à ce canal.");
        }

        return AbonnementAlerteDto.depuis(
                abonnements.save(new AbonnementAlerte(regle, canal)));
    }

    @Transactional
    public void supprimer(UUID id, String createurId) {
        AbonnementAlerte abonnement = abonnements
                .findByIdAndRegle_CreateurId(id, createurId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Abonnement introuvable ou inaccessible."));
        abonnements.delete(abonnement);
    }
}
