package com.skycast.forecastservice.service;

import com.skycast.forecastservice.client.MS1LocationClient;
import com.skycast.forecastservice.document.ActivitePlanifiee;
import com.skycast.forecastservice.document.PrevisionQuotidienne;
import com.skycast.forecastservice.dto.request.ActivitePlanifieeRequest;
import com.skycast.forecastservice.dto.response.ActivitePlanifieeResponse;
import com.skycast.forecastservice.enums.VerdictActivite;
import com.skycast.forecastservice.exception.ActivityLimitException;
import com.skycast.forecastservice.exception.ResourceNotFoundException;
import com.skycast.forecastservice.exception.ServiceUnavailableException;
import com.skycast.forecastservice.repository.ActivitePlanifieeRepository;
import com.skycast.forecastservice.repository.PrevisionQuotidienneRepository;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ActivitePlanifieeService {

    private static final int LIMITE_ACTIVITES = 10;
    private static final int HORIZON_JOURS = 6; // aujourd'hui + 6 = 7 jours

    private final ActivitePlanifieeRepository repository;
    private final PrevisionQuotidienneRepository previsionRepository;
    private final MS1LocationClient ms1Client;
    private final VerdictService verdictService;

    @Value("${ms1.verification.enabled:false}")
    private boolean ms1VerificationEnabled;

    // ── CRUD utilisateur ──────────────────────────────────────────────────────

    public ActivitePlanifieeResponse creer(ActivitePlanifieeRequest request, String auteurId) {
        // 1. Vérifier la ville dans MS1
        verifierVille(request.getVilleId());

        // 2. Valider la date : aujourd'hui → aujourd'hui + 6
        validerDate(request.getDateActivite());

        // 3. Vérifier la limite de 10 activités à venir
        long nombreAVenir = repository
                .findByAuteurIdAndDateActiviteGreaterThanEqual(auteurId, LocalDate.now())
                .size();
        if (nombreAVenir >= LIMITE_ACTIVITES) {
            throw new ActivityLimitException("Limite de " + LIMITE_ACTIVITES + " activités à venir atteinte.");
        }

        // 4. Calculer le verdict
        Optional<PrevisionQuotidienne> prevision =
                previsionRepository.findByVilleIdAndDate(request.getVilleId(), request.getDateActivite());

        VerdictActivite verdict = verdictService.calculer(prevision.orElse(null), request.getTypeActivite());
        String resume = verdictService.genererResume(verdict, prevision.orElse(null), request.getTypeActivite());

        // 5. Créer l'activité
        ActivitePlanifiee activite = ActivitePlanifiee.builder()
                .villeId(request.getVilleId())
                .auteurId(auteurId)
                .titre(request.getTitre())
                .typeActivite(request.getTypeActivite())
                .dateActivite(request.getDateActivite())
                .verdict(verdict)
                .resume(resume)
                .commentaire(request.getCommentaire())
                .creeLe(LocalDateTime.now())
                .modifieLe(LocalDateTime.now())
                .build();

        return toResponse(repository.save(activite));
    }

    public List<ActivitePlanifieeResponse> getMesActivites(String auteurId) {
        return repository.findByAuteurIdOrderByDateActiviteAsc(auteurId)
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    public ActivitePlanifieeResponse getById(String id, String auteurId) {
        ActivitePlanifiee activite = findOrThrow(id);
        checkAuteur(activite, auteurId);
        return toResponse(activite);
    }

    public ActivitePlanifieeResponse modifier(String id, ActivitePlanifieeRequest request, String auteurId) {
        ActivitePlanifiee activite = findOrThrow(id);
        checkAuteur(activite, auteurId);

        // Une activité passée n'est plus modifiable
        if (activite.getDateActivite().isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Impossible de modifier une activité dont la date est passée.");
        }

        // Valider la nouvelle date si elle change
        if (!activite.getDateActivite().equals(request.getDateActivite())) {
            validerDate(request.getDateActivite());
        }

        // Recalculer le verdict
        Optional<PrevisionQuotidienne> prevision =
                previsionRepository.findByVilleIdAndDate(request.getVilleId(), request.getDateActivite());
        VerdictActivite verdict = verdictService.calculer(prevision.orElse(null), request.getTypeActivite());
        String resume = verdictService.genererResume(verdict, prevision.orElse(null), request.getTypeActivite());

        activite.setVilleId(request.getVilleId());
        activite.setTitre(request.getTitre());
        activite.setTypeActivite(request.getTypeActivite());
        activite.setDateActivite(request.getDateActivite());
        activite.setVerdict(verdict);
        activite.setResume(resume);
        activite.setCommentaire(request.getCommentaire());
        activite.setModifieLe(LocalDateTime.now());

        return toResponse(repository.save(activite));
    }

    public void supprimer(String id, String auteurId) {
        ActivitePlanifiee activite = findOrThrow(id);
        checkAuteur(activite, auteurId);
        repository.deleteById(id);
    }

    // ── Recalcul après synchronisation ───────────────────────────────────────

    /**
     * Recalcule le verdict de toutes les activités à venir d'une ville.
     * Appelé par le service de synchronisation après une synchro réussie.
     */
    public void recalculerVerdictsPourVille(String villeId) {
        List<ActivitePlanifiee> activites =
                repository.findByVilleIdAndDateActiviteGreaterThanEqual(villeId, LocalDate.now());

        activites.forEach(activite -> {
            Optional<PrevisionQuotidienne> prevision =
                    previsionRepository.findByVilleIdAndDate(villeId, activite.getDateActivite());
            VerdictActivite verdict = verdictService.calculer(prevision.orElse(null), activite.getTypeActivite());
            String resume = verdictService.genererResume(verdict, prevision.orElse(null), activite.getTypeActivite());
            activite.setVerdict(verdict);
            activite.setResume(resume);
            activite.setModifieLe(LocalDateTime.now());
        });

        repository.saveAll(activites);
        log.info("[MS3] {} verdict(s) recalculé(s) pour villeId={}", activites.size(), villeId);
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private ActivitePlanifiee findOrThrow(String id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Activité introuvable : " + id));
    }

    private void checkAuteur(ActivitePlanifiee activite, String auteurId) {
        if (!activite.getAuteurId().equals(auteurId)) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Accès refusé : cette activité ne vous appartient pas.");
        }
    }

    private void validerDate(LocalDate date) {
        LocalDate today = LocalDate.now();
        LocalDate max = today.plusDays(HORIZON_JOURS);
        if (date.isBefore(today) || date.isAfter(max)) {
            throw new IllegalArgumentException(
                "La date de l'activité doit être comprise entre aujourd'hui et les "
                + HORIZON_JOURS + " prochains jours (inclus).");
        }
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

    private ActivitePlanifieeResponse toResponse(ActivitePlanifiee doc) {
        return ActivitePlanifieeResponse.builder()
                .id(doc.getId())
                .villeId(doc.getVilleId())
                .titre(doc.getTitre())
                .typeActivite(doc.getTypeActivite())
                .dateActivite(doc.getDateActivite())
                .verdict(doc.getVerdict())
                .resume(doc.getResume())
                .commentaire(doc.getCommentaire())
                .creeLe(doc.getCreeLe())
                .modifieLe(doc.getModifieLe())
                .build();
    }
}
