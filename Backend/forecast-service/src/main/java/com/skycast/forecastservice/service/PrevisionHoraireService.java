package com.skycast.forecastservice.service;

import com.skycast.forecastservice.client.MS1LocationClient;
import com.skycast.forecastservice.document.PrevisionHoraire;
import com.skycast.forecastservice.dto.request.PrevisionHoraireRequest;
import com.skycast.forecastservice.dto.response.PrevisionHoraireResponse;
import com.skycast.forecastservice.enums.SourcePrevision;
import com.skycast.forecastservice.exception.ConflictException;
import com.skycast.forecastservice.exception.ResourceNotFoundException;
import com.skycast.forecastservice.exception.ServiceUnavailableException;
import com.skycast.forecastservice.repository.PrevisionHoraireRepository;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class PrevisionHoraireService {

    private final PrevisionHoraireRepository repository;
    private final MS1LocationClient ms1Client;

    @Value("${ms1.verification.enabled:false}")
    private boolean ms1VerificationEnabled;

    // ── Lecture publique ──────────────────────────────────────────────────────

    public List<PrevisionHoraireResponse> getAll() {
        return repository.findAll().stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    public List<PrevisionHoraireResponse> getByVilleId(String villeId) {
        // Return the full 7-day forecast from CURRENT HOUR onwards (not past data).
        // Consumers such as MS5 need the complete horizon to evaluate 24h rain
        // probability and 2-consecutive-day heatwave rules; the UI slices 24h.
        LocalDateTime now = LocalDateTime.now();
        return repository.findByVilleIdOrderByDateHeureAsc(villeId)
                .stream()
                .filter(p -> !p.getDateHeure().isBefore(now)) // Only current and future hours
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    public PrevisionHoraireResponse getById(String id) {
        return toResponse(findOrThrow(id));
    }

    // ── CRUD Admin ────────────────────────────────────────────────────────────

    public PrevisionHoraireResponse creerManuelle(PrevisionHoraireRequest request, String adminId) {
        verifierVille(request.getVilleId());

        if (repository.existsByVilleIdAndDateHeure(request.getVilleId(), request.getDateHeure())) {
            throw new ConflictException(
                "Une prévision horaire existe déjà pour la ville " + request.getVilleId()
                + " à " + request.getDateHeure());
        }

        PrevisionHoraire doc = PrevisionHoraire.builder()
                .villeId(request.getVilleId())
                .dateHeure(request.getDateHeure())
                .temperature(request.getTemperature())
                .probabilitePluie(request.getProbabilitePluie())
                .condition(request.getCondition())
                .source(SourcePrevision.MANUELLE)
                .modifiePar(adminId)
                .modifieLe(LocalDateTime.now())
                .build();

        return toResponse(repository.save(doc));
    }

    public PrevisionHoraireResponse corriger(String id, PrevisionHoraireRequest request, String adminId) {
        PrevisionHoraire doc = findOrThrow(id);

        doc.setTemperature(request.getTemperature());
        doc.setProbabilitePluie(request.getProbabilitePluie());
        doc.setCondition(request.getCondition());
        doc.setModifiePar(adminId);
        doc.setModifieLe(LocalDateTime.now());

        return toResponse(repository.save(doc));
    }

    public void supprimer(String id) {
        findOrThrow(id);
        repository.deleteById(id);
    }

    public void purgerParVille(String villeId) {
        repository.deleteByVilleId(villeId);
    }

    // ── Utilisé par la synchronisation Open-Meteo ─────────────────────────────

    /**
     * Upsert d'une prévision : crée ou met à jour uniquement les prévisions OPEN_METEO.
     * Les prévisions MANUELLE ne sont jamais écrasées.
     */
    public void upsertOpenMeteo(PrevisionHoraire prevision) {
        repository.findByVilleIdAndDateHeure(prevision.getVilleId(), prevision.getDateHeure())
                .ifPresentOrElse(existing -> {
                    if (SourcePrevision.MANUELLE.equals(existing.getSource())) {
                        log.debug("[MS3] Prévision MANUELLE conservée pour {} à {}", existing.getVilleId(), existing.getDateHeure());
                    } else {
                        existing.setTemperature(prevision.getTemperature());
                        existing.setProbabilitePluie(prevision.getProbabilitePluie());
                        existing.setCondition(prevision.getCondition());
                        existing.setModifieLe(LocalDateTime.now());
                        repository.save(existing);
                    }
                }, () -> repository.save(prevision));
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private PrevisionHoraire findOrThrow(String id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Prévision horaire introuvable : " + id));
    }

    private void verifierVille(String villeId) {
        if (!ms1VerificationEnabled) {
            log.warn("[MS3] MS1 verification disabled – skipping city check for villeId={}", villeId);
            return;
        }
        try {
            ms1Client.getVilleById(Long.valueOf(villeId));
        } catch (FeignException.NotFound e) {
            throw new ResourceNotFoundException("Ville introuvable dans MS1 : " + villeId);
        } catch (Exception e) {
            log.warn("[MS3] MS1 unavailable, skipping city verification for villeId={}: {}", villeId, e.getMessage());
        }
    }

    private PrevisionHoraireResponse toResponse(PrevisionHoraire doc) {
        return PrevisionHoraireResponse.builder()
                .id(doc.getId())
                .villeId(doc.getVilleId())
                .dateHeure(doc.getDateHeure())
                .temperature(doc.getTemperature())
                .probabilitePluie(doc.getProbabilitePluie())
                .condition(doc.getCondition())
                .source(doc.getSource())
                .modifiePar(doc.getModifiePar())
                .modifieLe(doc.getModifieLe())
                .build();
    }
}
