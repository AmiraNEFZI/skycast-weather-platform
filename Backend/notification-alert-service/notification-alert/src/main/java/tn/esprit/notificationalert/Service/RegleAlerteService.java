package tn.esprit.notificationalert.Service;

import jakarta.persistence.EntityNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.notificationalert.Entity.RegleAlerte;
import tn.esprit.notificationalert.Repository.RegleAlerteRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class RegleAlerteService {

    private final RegleAlerteRepository repository;

    public RegleAlerteService(RegleAlerteRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public RegleAlerte creer(RegleAlerte regle, String createurId) {
        if (regle.getId() != null) {
            throw new IllegalArgumentException(
                    "Une nouvelle règle ne doit pas avoir d'identifiant.");
        }

        if (createurId == null || createurId.isBlank()) {
            throw new IllegalArgumentException("Créateur obligatoire.");
        }

        valider(regle);

        regle.rearmer();
        regle.setCreateurId(createurId);
        definirUnite(regle);

        return repository.save(regle);
    }

    public List<RegleAlerte> lister(String createurId) {
        return repository.findAllByCreateurId(createurId);
    }

    public RegleAlerte consulter(UUID id, String createurId) {
        return repository.findByIdAndCreateurId(id, createurId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Règle introuvable ou inaccessible."));
    }

    @Transactional
    public RegleAlerte modifier(
            UUID id,
            RegleAlerte modification,
            String createurId) {

        RegleAlerte existante =
                consulterPourModification(id, createurId);

        valider(modification);

        boolean changement =
                !existante.getLocalisationId()
                        .equals(modification.getLocalisationId())
                        || existante.getMesure() != modification.getMesure()
                        || existante.getOperateur() != modification.getOperateur()
                        || existante.getSeuil()
                        .compareTo(modification.getSeuil()) != 0
                        || existante.isActive() != modification.isActive();

        if (changement) {
            existante.rearmer();
        }

        existante.setLocalisationId(modification.getLocalisationId());
        existante.setMesure(modification.getMesure());
        existante.setOperateur(modification.getOperateur());
        existante.setSeuil(modification.getSeuil());
        existante.setActive(modification.isActive());

        definirUnite(existante);

        return repository.save(existante);
    }

    @Transactional
    public RegleAlerte changerActivation(
            UUID id,
            boolean active,
            String createurId) {

        RegleAlerte regle =
                consulterPourModification(id, createurId);

        if (regle.isActive() != active) {
            regle.rearmer();
            regle.setActive(active);
        }

        return repository.save(regle);
    }

    @Transactional
    public void supprimer(UUID id, String createurId) {
        RegleAlerte regle =
                consulterPourModification(id, createurId);

        repository.delete(regle);
    }

    private RegleAlerte consulterPourModification(
            UUID id,
            String createurId) {

        return repository.verrouillerParIdEtCreateur(id, createurId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Règle introuvable ou inaccessible."));
    }

    private void valider(RegleAlerte regle) {
        if (regle.getLocalisationId() == null
                || regle.getLocalisationId() <= 0) {

            throw new IllegalArgumentException(
                    "Identifiant de localisation invalide.");
        }

        if (regle.getMesure() == null
                || regle.getOperateur() == null
                || regle.getSeuil() == null) {

            throw new IllegalArgumentException(
                    "Mesure, opérateur et seuil obligatoires.");
        }

        BigDecimal seuil = regle.getSeuil().stripTrailingZeros();

        if (Math.max(seuil.scale(), 0) > 4
                || seuil.precision() - seuil.scale() > 8) {

            throw new IllegalArgumentException(
                    "Seuil limité à 8 chiffres entiers et 4 décimales.");
        }

        switch (regle.getMesure()) {
            case PROBABILITE_PLUIE -> {
                if (seuil.signum() < 0
                        || seuil.compareTo(BigDecimal.valueOf(100)) > 0) {

                    throw new IllegalArgumentException(
                            "La probabilité doit être entre 0 et 100.");
                }
            }

            case TEMPERATURE -> {
                // Les seuils négatifs sont autorisés.
            }

            default -> {
                if (seuil.signum() < 0) {
                    throw new IllegalArgumentException(
                            "Cette mesure exige un seuil positif ou nul.");
                }
            }
        }
    }

    private void definirUnite(RegleAlerte regle) {
        String unite = switch (regle.getMesure()) {
            case TEMPERATURE -> "CELSIUS";
            case PRECIPITATIONS -> "MM";
            case PROBABILITE_PLUIE -> "POURCENT";
            case VITESSE_VENT -> "KM_H";
            case PM2_5, PM10 -> "MICROGRAMMES_PAR_METRE_CUBE";
            case AQI, UV -> "INDICE";
        };

        regle.setUnite(unite);
    }
}