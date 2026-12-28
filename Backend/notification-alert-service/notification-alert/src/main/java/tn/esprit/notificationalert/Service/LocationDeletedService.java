package tn.esprit.notificationalert.Service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.notificationalert.Entity.AlertePubliqueVille;
import tn.esprit.notificationalert.Entity.RegleAlerte;
import tn.esprit.notificationalert.Repository.AlertePubliqueVilleRepository;
import tn.esprit.notificationalert.Repository.RegleAlerteRepository;

import java.util.List;

@Service
public class LocationDeletedService {

    private final RegleAlerteRepository regleAlerteRepository;
    private final AlertePubliqueVilleRepository alertePubliqueVilleRepository;

    public LocationDeletedService(
            RegleAlerteRepository regleAlerteRepository,
            AlertePubliqueVilleRepository alertePubliqueVilleRepository) {
        this.regleAlerteRepository = regleAlerteRepository;
        this.alertePubliqueVilleRepository = alertePubliqueVilleRepository;
    }

    /**
     * Supprime toutes les donnees MS5 rattachees a la ville supprimee.
     * Idempotent : une ville deja nettoyee renvoie des compteurs a zero.
     */
    @Transactional
    public ResultatSuppressionVille supprimerPourVille(Long cityId) {
        List<RegleAlerte> regles =
                regleAlerteRepository.findAllByLocalisationId(cityId);
        if (!regles.isEmpty()) {
            // Chargement puis suppression des entites pour que le cascade REMOVE
            // nettoie aussi les abonnements lies aux regles.
            regleAlerteRepository.deleteAll(regles);
        }

        List<AlertePubliqueVille> alertes =
                alertePubliqueVilleRepository.findAllByCityId(cityId);
        if (!alertes.isEmpty()) {
            alertePubliqueVilleRepository.deleteAll(alertes);
        }

        return new ResultatSuppressionVille(regles.size(), alertes.size());
    }

    public record ResultatSuppressionVille(int reglesSupprimees, int alertesPubliquesSupprimees) {
    }
}
