package com.skycast.forecastservice.service;

import com.skycast.forecastservice.client.MS1LocationClient;
import com.skycast.forecastservice.document.ConfigurationSynchronisation;
import com.skycast.forecastservice.dto.request.ConfigurationSynchronisationRequest;
import com.skycast.forecastservice.dto.response.ConfigurationSynchronisationResponse;
import com.skycast.forecastservice.exception.ConflictException;
import com.skycast.forecastservice.exception.ResourceNotFoundException;
import com.skycast.forecastservice.repository.ConfigurationSynchronisationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ConfigurationSynchronisationService {

    private final ConfigurationSynchronisationRepository repository;
    private final MS1LocationClient ms1Client;

    @Value("${ms1.verification.enabled:false}")
    private boolean ms1VerificationEnabled;

    // ── CRUD Admin ────────────────────────────────────────────────────────────

    public ConfigurationSynchronisationResponse creer(ConfigurationSynchronisationRequest request, String adminId) {
        verifierVilleSiNecessaire(request.getVilleId());

        if (repository.existsByVilleId(request.getVilleId())) {
            throw new ConflictException(
                "Une configuration de synchronisation existe déjà pour la ville : " + request.getVilleId());
        }

        ConfigurationSynchronisation doc = ConfigurationSynchronisation.builder()
                .villeId(request.getVilleId())
                .active(request.getActive() != null ? request.getActive() : true)
                .frequenceHeures(request.getFrequenceHeures() != null ? request.getFrequenceHeures() : 3)
                .joursPrevision(request.getJoursPrevision() != null ? request.getJoursPrevision() : 7)
                .modifiePar(adminId)
                .build();

        return toResponse(repository.save(doc));
    }

    public List<ConfigurationSynchronisationResponse> getAll() {
        return repository.findAll().stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    public ConfigurationSynchronisationResponse getById(String id) {
        return toResponse(findOrThrow(id));
    }

    public ConfigurationSynchronisationResponse modifier(String id,
                                                          ConfigurationSynchronisationRequest request,
                                                          String adminId) {
        ConfigurationSynchronisation doc = findOrThrow(id);

        if (request.getActive() != null)          doc.setActive(request.getActive());
        if (request.getFrequenceHeures() != null)  doc.setFrequenceHeures(request.getFrequenceHeures());
        if (request.getJoursPrevision() != null)   doc.setJoursPrevision(request.getJoursPrevision());
        doc.setModifiePar(adminId);

        return toResponse(repository.save(doc));
    }

    public void supprimer(String id) {
        findOrThrow(id);
        repository.deleteById(id);
    }

    // ── Used by scheduler ─────────────────────────────────────────────────────

    public List<ConfigurationSynchronisation> getConfigurationsActives() {
        return repository.findByActiveTrue();
    }

    public void mettreAJourStatut(ConfigurationSynchronisation config,
                                   java.time.LocalDateTime derniereSynchro,
                                   String statut) {
        config.setDerniereSynchro(derniereSynchro);
        config.setStatutDerniereSynchro(statut);
        repository.save(config);
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private ConfigurationSynchronisation findOrThrow(String id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Configuration introuvable : " + id));
    }

    /**
     * Verifies the city exists in MS1 only when ms1.verification.enabled=true.
     * When MS1 is offline (dev mode), the check is skipped with a warning.
     */
    private void verifierVilleSiNecessaire(String villeId) {
        if (!ms1VerificationEnabled) {
            log.warn("[MS3] MS1 verification disabled – skipping city check for villeId={}", villeId);
            return;
        }
        try {
            ms1Client.getVilleById(Long.parseLong(villeId));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("villeId invalide (doit être numérique): " + villeId);
        } catch (feign.FeignException.NotFound e) {
            throw new ResourceNotFoundException("Ville introuvable dans MS1 : " + villeId);
        } catch (Exception e) {
            log.warn("[MS3] MS1 unavailable, skipping city verification for villeId={}: {}", villeId, e.getMessage());
        }
    }

    private ConfigurationSynchronisationResponse toResponse(ConfigurationSynchronisation doc) {
        return ConfigurationSynchronisationResponse.builder()
                .id(doc.getId())
                .villeId(doc.getVilleId())
                .active(doc.getActive())
                .frequenceHeures(doc.getFrequenceHeures())
                .joursPrevision(doc.getJoursPrevision())
                .derniereSynchro(doc.getDerniereSynchro())
                .statutDerniereSynchro(doc.getStatutDerniereSynchro())
                .modifiePar(doc.getModifiePar())
                .build();
    }
}
