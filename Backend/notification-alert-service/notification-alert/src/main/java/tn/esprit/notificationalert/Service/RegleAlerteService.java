package tn.esprit.notificationalert.Service;

import jakarta.persistence.EntityNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.notificationalert.Entity.RegleAlerte;
import tn.esprit.notificationalert.Repository.RegleAlerteRepository;

import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class RegleAlerteService {

    private final RegleAlerteRepository repository;

    public RegleAlerteService(RegleAlerteRepository repository) {
        this.repository = repository;
    }

    // CREATE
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
        regle.setCreateurId(createurId);
        definirUnite(regle);

        return repository.save(regle);
    }

    // READ: all rules belonging to one user
    public List<RegleAlerte> lister(String createurId) {
        return repository.findAllByCreateurId(createurId);
    }

    // READ: one rule belonging to that user
    public RegleAlerte consulter(UUID id, String createurId) {
        return repository.findByIdAndCreateurId(id, createurId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Règle introuvable ou inaccessible."));
    }

    // UPDATE: replace the editable fields
    @Transactional
    public RegleAlerte modifier(
            UUID id, RegleAlerte modification, String createurId) {

        RegleAlerte existante = consulter(id, createurId);
        valider(modification);

        existante.setLocalisationId(modification.getLocalisationId());
        existante.setMesure(modification.getMesure());
        existante.setOperateur(modification.getOperateur());
        existante.setSeuil(modification.getSeuil());
        existante.setActive(modification.isActive());
        definirUnite(existante);

        return repository.save(existante);
    }

    // Activate or deactivate without replacing other fields
    @Transactional
    public RegleAlerte changerActivation(
            UUID id, boolean active, String createurId) {

        RegleAlerte regle = consulter(id, createurId);
        regle.setActive(active);

        return repository.save(regle);
    }

    // DELETE
    @Transactional
    public void supprimer(UUID id, String createurId) {
        RegleAlerte regle = consulter(id, createurId);
        repository.delete(regle);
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

        // Match the database column: 8 integer digits, 4 decimal digits.
        var seuil = regle.getSeuil().stripTrailingZeros();
        if (Math.max(seuil.scale(), 0) > 4
                || seuil.precision() - seuil.scale() > 8) {
            throw new IllegalArgumentException(
                    "Seuil limité à 8 chiffres entiers et 4 décimales.");
        }

        switch (regle.getMesure()) {
            case PROBABILITE_PLUIE -> {
                if (seuil.signum() < 0
                        || seuil.compareTo(
                        java.math.BigDecimal.valueOf(100)) > 0) {
                    throw new IllegalArgumentException(
                            "La probabilité doit être entre 0 et 100.");
                }
            }
            case TEMPERATURE -> {
                // Negative temperature thresholds are allowed.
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