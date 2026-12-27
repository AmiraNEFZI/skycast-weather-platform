package com.skycast.forecastservice.service;

import com.skycast.forecastservice.document.ConfigurationSynchronisation;
import com.skycast.forecastservice.dto.request.ConfigurationSynchronisationRequest;
import com.skycast.forecastservice.dto.response.ConfigurationSynchronisationResponse;
import com.skycast.forecastservice.exception.ConflictException;
import com.skycast.forecastservice.exception.ResourceNotFoundException;
import com.skycast.forecastservice.repository.ConfigurationSynchronisationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ConfigurationSynchronisationService {

    private final ConfigurationSynchronisationRepository repository;
    private final VilleService villeService;

    // ── CRUD Admin ────────────────────────────────────────────────────────────

    public ConfigurationSynchronisationResponse creer(ConfigurationSynchronisationRequest request, String adminId) {
        villeService.verifier(request.getVilleId());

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

    // ── Auto-sync (get or create) ────────────────────────────────────────────

    /**
     * Get existing config for villeId, or create a default one if missing.
     * Idempotent: safe to call multiple times.
     * Returns null if admin disabled this city's config.
     * 
     * @param villeId The city ID
     * @return ConfigurationSynchronisation (active), or null if disabled
     * @throws ResourceNotFoundException if city doesn't exist in MS1 (404)
     * @throws ServiceUnavailableException if MS1 is unavailable (503)
     */
    public ConfigurationSynchronisation getOrCreateDefault(String villeId) {
        log.info("[MS3-ConfigService] getOrCreateDefault for villeId={}", villeId);

        // 1. Check if config already exists
        var existing = repository.findByVilleId(villeId);
        if (existing.isPresent()) {
            ConfigurationSynchronisation config = existing.get();
            log.debug("[MS3-ConfigService] Config found for villeId={}, active={}", villeId, config.getActive());
            // Return even if disabled - caller decides whether to sync
            return config;
        }

        // 2. City doesn't exist in config - verify it exists in MS1
        log.debug("[MS3-ConfigService] No config for villeId={}. Verifying with MS1...", villeId);
        villeService.verifier(villeId); // Throws 404 if not found, 503 if MS1 down

        // 3. City exists in MS1 - create default config
        ConfigurationSynchronisation newConfig = ConfigurationSynchronisation.builder()
                .villeId(villeId)
                .active(true)
                .frequenceHeures(3) // Default 3-hour refresh
                .joursPrevision(7)  // Default 7-day forecast
                .derniereSynchro(null) // Will be set after first sync
                .statutDerniereSynchro(null)
                .modifiePar("system-auto") // Auto-created by system
                .build();

        ConfigurationSynchronisation saved = repository.save(newConfig);
        log.info("[MS3-ConfigService] Created default config for villeId={}: id={}", villeId, saved.getId());
        return saved;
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
