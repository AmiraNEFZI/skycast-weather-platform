package com.skycast.forecastservice.service;

import com.skycast.forecastservice.client.MS1LocationClient;
import com.skycast.forecastservice.document.PrevisionQuotidienne;
import com.skycast.forecastservice.dto.request.PrevisionQuotidienneRequest;
import com.skycast.forecastservice.dto.response.PrevisionQuotidienneResponse;
import com.skycast.forecastservice.enums.SourcePrevision;
import com.skycast.forecastservice.exception.ConflictException;
import com.skycast.forecastservice.exception.ResourceNotFoundException;
import com.skycast.forecastservice.exception.ServiceUnavailableException;
import com.skycast.forecastservice.producer.ForecastProducer;
import com.skycast.forecastservice.repository.PrevisionQuotidienneRepository;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class PrevisionQuotidienneService {

    private final PrevisionQuotidienneRepository repository;
    private final MS1LocationClient ms1Client;
    private final ForecastProducer forecastProducer;

    @Value("${ms1.verification.enabled:false}")
    private boolean ms1VerificationEnabled;

    @Value("${rabbitmq.enabled:true}")
    private boolean rabbitmqEnabled;

    // ── Lecture publique ──────────────────────────────────────────────────────

    public List<PrevisionQuotidienneResponse> getAll() {
        return repository.findAll().stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    public List<PrevisionQuotidienneResponse> getByVilleId(String villeId) {
        // Return forecasts from TODAY onwards (not past data)
        java.time.LocalDate today = java.time.LocalDate.now();
        return repository.findByVilleIdOrderByDateAsc(villeId)
                .stream()
                .filter(p -> !p.getDate().isBefore(today)) // Only current and future dates
                .limit(7) // Max 7 days
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    public PrevisionQuotidienneResponse getById(String id) {
        return toResponse(findOrThrow(id));
    }

    // ── CRUD Admin ────────────────────────────────────────────────────────────

    public PrevisionQuotidienneResponse creerManuelle(PrevisionQuotidienneRequest request, String adminId) {
        verifierVille(request.getVilleId());

        if (repository.existsByVilleIdAndDate(request.getVilleId(), request.getDate())) {
            throw new ConflictException(
                "Une prévision quotidienne existe déjà pour la ville "
                + request.getVilleId() + " le " + request.getDate());
        }

        PrevisionQuotidienne doc = PrevisionQuotidienne.builder()
                .villeId(request.getVilleId())
                .date(request.getDate())
                .temperatureMin(request.getTemperatureMin())
                .temperatureMax(request.getTemperatureMax())
                .condition(request.getCondition())
                .source(SourcePrevision.MANUELLE)
                .modifiePar(adminId)
                .modifieLe(LocalDateTime.now())
                .build();

        PrevisionQuotidienne saved = repository.save(doc);

        if (rabbitmqEnabled) {
            String message = "Nouvelle prévision quotidienne disponible : " 
                    + saved.getVilleId() + " le " + saved.getDate() 
                    + " (" + saved.getTemperatureMin() + "°C - " + saved.getTemperatureMax() + "°C)";
            
            forecastProducer.envoyerNotification(message);
        } else {
            log.info("[MS3] RabbitMQ désactivé - notification non envoyée pour: {} le {}", 
                    saved.getVilleId(), saved.getDate());
        }

        return toResponse(saved);
    }

    public PrevisionQuotidienneResponse corriger(String id, PrevisionQuotidienneRequest request, String adminId) {
        PrevisionQuotidienne doc = findOrThrow(id);

        doc.setTemperatureMin(request.getTemperatureMin());
        doc.setTemperatureMax(request.getTemperatureMax());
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
     * Upsert : crée ou met à jour uniquement les prévisions OPEN_METEO.
     * Les prévisions MANUELLE ne sont jamais écrasées.
     */
    public void upsertOpenMeteo(PrevisionQuotidienne prevision) {
        repository.findByVilleIdAndDate(prevision.getVilleId(), prevision.getDate())
                .ifPresentOrElse(existing -> {
                    if (SourcePrevision.MANUELLE.equals(existing.getSource())) {
                        log.debug("[MS3] Prévision MANUELLE conservée pour {} le {}", existing.getVilleId(), existing.getDate());
                    } else {
                        existing.setTemperatureMin(prevision.getTemperatureMin());
                        existing.setTemperatureMax(prevision.getTemperatureMax());
                        existing.setProbabilitePluie(prevision.getProbabilitePluie());
                        existing.setCondition(prevision.getCondition());
                        existing.setModifieLe(LocalDateTime.now());
                        repository.save(existing);
                    }
                }, () -> repository.save(prevision));
    }

    /** Récupère une prévision quotidienne par ville et date (utilisé par ActivitePlanifieeService) */
    public Optional<PrevisionQuotidienne> findByVilleIdAndDate(String villeId, java.time.LocalDate date) {
        return repository.findByVilleIdAndDate(villeId, date);
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private PrevisionQuotidienne findOrThrow(String id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Prévision quotidienne introuvable : " + id));
    }

    private void verifierVille(String villeId) {
        if (!ms1VerificationEnabled) {
            log.warn("[MS3] MS1 verification disabled – skipping city check for villeId={}", villeId);
            return;
        }
        try {
            ms1Client.getVilleById(Long.parseLong(villeId));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("villeId invalide (doit être numérique): " + villeId);
        } catch (FeignException.NotFound e) {
            throw new ResourceNotFoundException("Ville introuvable dans MS1 : " + villeId);
        } catch (Exception e) {
            log.warn("[MS3] MS1 unavailable, skipping city verification for villeId={}: {}", villeId, e.getMessage());
        }
    }

    public PrevisionQuotidienneResponse toResponse(PrevisionQuotidienne doc) {
        return PrevisionQuotidienneResponse.builder()
                .id(doc.getId())
                .villeId(doc.getVilleId())
                .date(doc.getDate())
                .temperatureMin(doc.getTemperatureMin())
                .temperatureMax(doc.getTemperatureMax())
                .probabilitePluie(doc.getProbabilitePluie())
                .condition(doc.getCondition())
                .source(doc.getSource())
                .modifiePar(doc.getModifiePar())
                .modifieLe(doc.getModifieLe())
                .build();
    }
}
