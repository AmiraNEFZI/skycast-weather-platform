package com.skycast.forecastservice.service;

import com.skycast.forecastservice.document.*;
import com.skycast.forecastservice.dto.request.AdminActiviteRequest;
import com.skycast.forecastservice.dto.response.*;
import com.skycast.forecastservice.enums.*;
import com.skycast.forecastservice.exception.ResourceNotFoundException;
import com.skycast.forecastservice.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.*;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.*;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AdminService {

    private final ActivitePlanifieeRepository activiteRepo;
    private final PrevisionHoraireRepository horaireRepo;
    private final PrevisionQuotidienneRepository quotidienneRepo;
    private final ConfigurationSynchronisationRepository configRepo;
    private final HistoriqueSynchronisationRepository histoRepo;
    private final MongoTemplate mongoTemplate;
    private final VilleService villeService;
    private final VerdictService verdictService;
    private final PrevisionQuotidienneRepository previsionRepo;

    // ══════════════════════════════════════════════════════════════════════════
    // ADMIN ACTIVITIES
    // ══════════════════════════════════════════════════════════════════════════

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
        "creeLe", "modifieLe", "dateActivite", "verdict", "typeActivite"
    );

    public Page<AdminActiviteDto> getAllActivities(
            String villeId, String utilisateurId, TypeActivite type, VerdictActivite verdict,
            StatutModeration statutModeration,
            LocalDate dateDebut, LocalDate dateFin, String search,
            int page, int size, String sortBy, String sortDir) {

        Criteria criteria = new Criteria();
        List<Criteria> criteriaList = new ArrayList<>();

        if (villeId != null && !villeId.isEmpty()) {
            criteriaList.add(Criteria.where("villeId").is(villeId));
        }
        if (utilisateurId != null && !utilisateurId.isEmpty()) {
            criteriaList.add(Criteria.where("auteurId").is(utilisateurId));
        }
        if (type != null) {
            criteriaList.add(Criteria.where("typeActivite").is(type));
        }
        if (verdict != null) {
            criteriaList.add(Criteria.where("verdict").is(verdict));
        }
        if (statutModeration != null) {
            criteriaList.add(Criteria.where("statutModeration").is(statutModeration));
        }
        if (dateDebut != null && dateFin != null) {
            criteriaList.add(Criteria.where("dateActivite").gte(dateDebut).lte(dateFin));
        } else if (dateDebut != null) {
            // Single date: match that specific day only
            LocalDate nextDay = dateDebut.plusDays(1);
            criteriaList.add(Criteria.where("dateActivite").gte(dateDebut).lt(nextDay));
        }
        if (search != null && !search.isEmpty()) {
            // Escape special regex characters to prevent errors like searching "("
            String escapedSearch = java.util.regex.Pattern.quote(search);
            criteriaList.add(new Criteria().orOperator(
                    Criteria.where("titre").regex(escapedSearch, "i"),
                    Criteria.where("commentaire").regex(escapedSearch, "i")
            ));
        }

        if (!criteriaList.isEmpty()) {
            criteria.andOperator(criteriaList.toArray(new Criteria[0]));
        }

        // Map frontend field names to actual entity fields and validate
        String actualSortField = switch(sortBy != null ? sortBy : "creeLe") {
            case "dateCreation" -> "creeLe";
            case "dateModification" -> "modifieLe";
            default -> sortBy;
        };
        
        // Whitelist validation - prevent injection
        if (!ALLOWED_SORT_FIELDS.contains(actualSortField)) {
            actualSortField = "creeLe"; // safe default
        }

        Sort sort = Sort.by(sortDir.equalsIgnoreCase("asc") ? Sort.Direction.ASC : Sort.Direction.DESC, actualSortField);
        Pageable pageable = PageRequest.of(page, size, sort);

        List<ActivitePlanifiee> activities = mongoTemplate.find(
                org.springframework.data.mongodb.core.query.Query.query(criteria).with(pageable),
                ActivitePlanifiee.class
        );

        long total = mongoTemplate.count(org.springframework.data.mongodb.core.query.Query.query(criteria), ActivitePlanifiee.class);

        List<AdminActiviteDto> dtos = activities.stream()
                .map(this::toAdminActiviteDto)
                .collect(Collectors.toList());

        return new PageImpl<>(dtos, pageable, total);
    }

    public AdminActiviteDto getActivityById(String id) {
        ActivitePlanifiee activity = activiteRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Activité introuvable: " + id));
        return toAdminActiviteDto(activity);
    }

    // Les admins ne peuvent PAS créer/modifier/supprimer les activités
    // Ces opérations sont réservées aux utilisateurs propriétaires via ActivitePlanifieeController

    // ══════════════════════════════════════════════════════════════════════════
    // MODERATION ADMINISTRATIVE
    // ══════════════════════════════════════════════════════════════════════════

    /**
     * Ajoute une note administrative et/ou change le statut de modération.
     * L'admin ne modifie PAS le contenu de l'activité, seulement la modération.
     */
    public AdminActiviteDto modererActivite(String activityId, com.skycast.forecastservice.dto.request.ModerationRequest request, String adminId) {
        ActivitePlanifiee activity = activiteRepo.findById(activityId)
                .orElseThrow(() -> new ResourceNotFoundException("Activité introuvable: " + activityId));

        // Mettre à jour les champs de modération
        activity.setStatutModeration(request.getStatutModeration());
        activity.setNoteAdministrative(request.getNoteAdministrative());
        activity.setAdminModerateur(adminId);
        activity.setDateModerationAdmin(LocalDateTime.now());

        log.info("[MODERATION] Admin {} a modéré l'activité {} avec statut {}", 
                adminId, activityId, request.getStatutModeration());

        return toAdminActiviteDto(activiteRepo.save(activity));
    }

    /**
     * Exporte toutes les activités pour analyse (CSV, Excel, etc.)
     * Filtre optionnel par statut de modération
     */
    public List<AdminActiviteDto> exportActivities(com.skycast.forecastservice.enums.StatutModeration statut) {
        List<ActivitePlanifiee> activities;
        
        if (statut != null) {
            activities = activiteRepo.findByStatutModeration(statut);
        } else {
            activities = activiteRepo.findAll();
        }

        return activities.stream()
                .map(this::toAdminActiviteDto)
                .collect(Collectors.toList());
    }

    // ══════════════════════════════════════════════════════════════════════════
    // STATISTICS
    // ══════════════════════════════════════════════════════════════════════════

    public AdminStatisticsDto getStatistics(String period, LocalDateTime customStart, LocalDateTime customEnd) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime start, end;

        // Determine period
        switch (period != null ? period.toLowerCase() : "today") {
            case "7days":
                start = now.minusDays(7);
                end = now;
                break;
            case "30days":
                start = now.minusDays(30);
                end = now;
                break;
            case "custom":
                start = customStart != null ? customStart : now.minusDays(7);
                end = customEnd != null ? customEnd : now;
                break;
            default: // today
                start = now.toLocalDate().atStartOfDay();
                end = now;
        }

        // Calculate totals
        AdminStatisticsDto.TotalsDto totals = AdminStatisticsDto.TotalsDto.builder()
                .previsionsHoraires(horaireRepo.count())
                .previsionsQuotidiennes(quotidienneRepo.count())
                .activites(activiteRepo.count())
                .configurationsActives(configRepo.countByActive(true))
                .utilisateursDistincts((long) activiteRepo.findAll().stream()
                        .map(ActivitePlanifiee::getAuteurId)
                        .collect(Collectors.toSet()).size())
                .build();

        // Activities by type
        List<AdminStatisticsDto.ActiviteParTypeDto> activitesParType = Arrays.stream(TypeActivite.values())
                .map(type -> AdminStatisticsDto.ActiviteParTypeDto.builder()
                        .type(type.name())
                        .count(activiteRepo.countByTypeActivite(type))
                        .build())
                .collect(Collectors.toList());

        // Activities by verdict
        List<AdminStatisticsDto.ActiviteParVerdictDto> activitesParVerdict = Arrays.stream(VerdictActivite.values())
                .map(verdict -> AdminStatisticsDto.ActiviteParVerdictDto.builder()
                        .verdict(verdict.name())
                        .count(activiteRepo.countByVerdict(verdict))
                        .build())
                .collect(Collectors.toList());

        // Synchronization stats
        long totalSyncs = histoRepo.count();
        long syncsReussies = histoRepo.countBySucces(true);
        long syncsEchouees = histoRepo.countBySucces(false);
        double tauxSucces = totalSyncs > 0 ? (syncsReussies * 100.0 / totalSyncs) : 0.0;

        List<AdminStatisticsDto.HistoriqueSynchronisationDto> echecsRecents = histoRepo
                .findBySuccesFalseOrderByDateDebutDesc()
                .stream()
                .limit(10)
                .map(h -> AdminStatisticsDto.HistoriqueSynchronisationDto.builder()
                        .id(h.getId())
                        .villeId(h.getVilleId())
                        .villeNom(h.getVilleNom())
                        .dateDebut(h.getDateDebut())
                        .succes(h.getSucces())
                        .messageErreur(h.getMessageErreur())
                        .build())
                .collect(Collectors.toList());

        AdminStatisticsDto.SynchronisationStatsDto syncStats = AdminStatisticsDto.SynchronisationStatsDto.builder()
                .tauxSucces(tauxSucces)
                .totalSyncs(totalSyncs)
                .syncsReussies(syncsReussies)
                .syncsEchouees(syncsEchouees)
                .dernieresSyncs(Collections.emptyList()) // Will be populated separately
                .echecsRecents(echecsRecents)
                .build();

        // Recent events
        List<AdminStatisticsDto.EvenementRecentDto> evenementsRecents = new ArrayList<>();
        activiteRepo.findTop10ByOrderByCreeLe().forEach(a ->
                evenementsRecents.add(AdminStatisticsDto.EvenementRecentDto.builder()
                        .type("CREATION")
                        .entite("ACTIVITE")
                        .description("Nouvelle activité: " + a.getTypeActivite())
                        .date(a.getCreeLe())
                        .utilisateur(a.getAuteurId())
                        .build())
        );

        // Period comparison
        LocalDateTime prevStart = start.minus(ChronoUnit.DAYS.between(start, end), ChronoUnit.DAYS);
        LocalDateTime prevEnd = start;

        AdminStatisticsDto.PeriodDataDto currentPeriod = AdminStatisticsDto.PeriodDataDto.builder()
                .activites(activiteRepo.countByCreeLeBetween(start, end))
                .previsionsHoraires(horaireRepo.countByModifieLeBetween(start, end))
                .previsionsQuotidiennes(quotidienneRepo.countByModifieLeBetween(start, end))
                .synchronisations(histoRepo.countByDateDebutBetween(prevStart, prevEnd))
                .build();

        AdminStatisticsDto.PeriodDataDto previousPeriod = AdminStatisticsDto.PeriodDataDto.builder()
                .activites(activiteRepo.countByCreeLeBetween(prevStart, prevEnd))
                .previsionsHoraires(horaireRepo.countByModifieLeBetween(prevStart, prevEnd))
                .previsionsQuotidiennes(quotidienneRepo.countByModifieLeBetween(prevStart, prevEnd))
                .synchronisations(histoRepo.countByDateDebutBetween(prevStart, prevEnd))
                .build();

        AdminStatisticsDto.TrendDto trends = calculateTrends(currentPeriod, previousPeriod);

        AdminStatisticsDto.ComparisonDto comparison = AdminStatisticsDto.ComparisonDto.builder()
                .periodeActuelle(currentPeriod)
                .periodePrecedente(previousPeriod)
                .tendances(trends)
                .build();

        return AdminStatisticsDto.builder()
                .totaux(totals)
                .activitesParType(activitesParType)
                .activitesParVerdict(activitesParVerdict)
                .previsionsParVille(Collections.emptyList())
                .previsionsParSource(Collections.emptyList())
                .previsionsParCondition(Collections.emptyList())
                .synchronisation(syncStats)
                .evenementsRecents(evenementsRecents)
                .comparaison(comparison)
                .dateMiseAJour(LocalDateTime.now())
                .build();
    }

    private AdminStatisticsDto.TrendDto calculateTrends(
            AdminStatisticsDto.PeriodDataDto current,
            AdminStatisticsDto.PeriodDataDto previous) {
        return AdminStatisticsDto.TrendDto.builder()
                .activitesEvolution(calculatePercentageChange(previous.getActivites(), current.getActivites()))
                .previsionsHorairesEvolution(calculatePercentageChange(previous.getPrevisionsHoraires(), current.getPrevisionsHoraires()))
                .previsionsQuotidiennesEvolution(calculatePercentageChange(previous.getPrevisionsQuotidiennes(), current.getPrevisionsQuotidiennes()))
                .synchronisationsEvolution(calculatePercentageChange(previous.getSynchronisations(), current.getSynchronisations()))
                .build();
    }

    private Double calculatePercentageChange(Long previous, Long current) {
        if (previous == null || previous == 0) {
            return current != null && current > 0 ? 100.0 : 0.0;
        }
        return ((current - previous) * 100.0) / previous;
    }

    private AdminActiviteDto toAdminActiviteDto(ActivitePlanifiee activity) {
        // Fetch city name from MS1
        String villeNom = "";
        try {
            villeNom = villeService.getVille(activity.getVilleId()).getName();
        } catch (Exception e) {
            log.warn("Could not fetch city name for villeId={}: {}", activity.getVilleId(), e.getMessage());
        }

        return AdminActiviteDto.builder()
                .id(activity.getId())
                .villeId(activity.getVilleId())
                .villeNom(villeNom) // Include city name
                .utilisateurId(activity.getAuteurId())
                .titre(activity.getTitre()) // Include title
                .commentaire(activity.getCommentaire()) // Include comment
                .type(activity.getTypeActivite())
                .dateActivite(activity.getDateActivite())
                .heureDebut(activity.getHeureDebut()) // Include time fields
                .dureeHeures(activity.getDureeHeures())
                .verdict(activity.getVerdict())
                .raisonVerdict(activity.getResume())
                // Champs de modération
                .statutModeration(activity.getStatutModeration())
                .noteAdministrative(activity.getNoteAdministrative())
                .adminModerateur(activity.getAdminModerateur())
                .dateModerationAdmin(activity.getDateModerationAdmin())
                .dateCreation(activity.getCreeLe())
                .dateModification(activity.getModifieLe())
                .build();
    }
}
