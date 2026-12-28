package tn.esprit.weatherhistory.service;

import feign.FeignException;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClientException;
import tn.esprit.weatherhistory.client.LocationClient;
import tn.esprit.weatherhistory.client.OpenMeteoArchiveClient;
import tn.esprit.weatherhistory.client.dto.CityDto;
import tn.esprit.weatherhistory.client.dto.OpenMeteoArchiveResponse;
import tn.esprit.weatherhistory.dto.ImportLogResponse;
import tn.esprit.weatherhistory.dto.ImportRequest;
import tn.esprit.weatherhistory.dto.ImportResponse;
import tn.esprit.weatherhistory.entity.ImportLog;
import tn.esprit.weatherhistory.entity.ImportLog.StatutImport;
import tn.esprit.weatherhistory.entity.ObservationMeteo;
import tn.esprit.weatherhistory.entity.ObservationMeteo.SourceDonnees;
import tn.esprit.weatherhistory.exception.ResourceNotFoundException;
import tn.esprit.weatherhistory.repository.ImportLogRepository;
import tn.esprit.weatherhistory.repository.ObservationMeteoRepository;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/**
 * Service d'import de données météo historiques depuis Open-Meteo Archive.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ImportService {

    private final LocationClient locationClient;
    private final OpenMeteoArchiveClient openMeteoClient;
    private final ObservationMeteoRepository observationRepository;
    private final ImportLogRepository importLogRepository;

    @Value("${ms1.verification.enabled:false}")
    private boolean ms1VerificationEnabled;

    /**
     * Importer les données historiques pour une ville depuis Open-Meteo Archive.
     * Pas de transaction englobante : le journal d'echec doit etre conserve meme si
     * l'import echoue, et les erreurs metier/HTTP remontent avec leur vrai type.
     */
    public ImportResponse importHistoricalData(ImportRequest request) {
        // Validation période
        if (!request.isPeriodeValide()) {
            throw new IllegalArgumentException("La date de début doit être <= date de fin");
        }

        long days = ChronoUnit.DAYS.between(request.dateDebut(), request.dateFin()) + 1;
        log.info("Début import pour ville {} : {} -> {} ({} jours)",
                request.villeId(), request.dateDebut(), request.dateFin(), days);

        ImportLog importLog = new ImportLog();
        importLog.setVilleId(request.villeId());
        importLog.setDateDebut(request.dateDebut());
        importLog.setDateFin(request.dateFin());

        try {
            // Récupérer les infos de la ville depuis MS1
            CityDto city = fetchCityInfo(request.villeId());

            // Appeler Open-Meteo Archive
            OpenMeteoArchiveResponse meteoData = openMeteoClient.fetchHistoricalData(
                    city.latitude(), city.longitude(), request.dateDebut(), request.dateFin());

            // Insérer/mettre à jour les observations (upsert)
            int nbImportees = upsertObservations(request.villeId(), city.name(), meteoData);

            // Journaliser succès
            importLog.setNbLignes(nbImportees);
            importLog.setStatut(nbImportees > 0 ? StatutImport.SUCCESS : StatutImport.PARTIAL);
            importLog.setMessage(String.format("Import réussi : %d observations", nbImportees));

            ImportLog saved = importLogRepository.save(importLog);

            log.info("Import terminé pour ville {} : {} observations importées", request.villeId(), nbImportees);

            return new ImportResponse(
                    saved.getId(), request.villeId(), city.name(),
                    nbImportees, saved.getStatut(), saved.getMessage(), saved.getCreatedAt());

        } catch (RuntimeException e) {
            // Journaliser échec
            importLog.setNbLignes(0);
            importLog.setStatut(StatutImport.FAILED);
            importLog.setMessage("Erreur : " + e.getMessage());
            importLogRepository.save(importLog);

            log.error("Échec import pour ville {} : {}", request.villeId(), e.getMessage(), e);

            if (e instanceof FeignException
                    || e instanceof RestClientException
                    || e instanceof IllegalArgumentException) {
                throw e;
            }
            throw new RuntimeException("Échec import : " + e.getMessage(), e);
        }
    }

    /**
     * Journal des imports Open-Meteo, paginé et filtrable.
     * Le filtre from/to sélectionne les imports dont la période couverte chevauche [from, to].
     */
    @Transactional(readOnly = true)
    public Page<ImportLogResponse> getImportLogs(
            String villeId, StatutImport statut, LocalDate from, LocalDate to, int page, int size) {
        if (page < 0) {
            throw new IllegalArgumentException("Le numéro de page doit être >= 0");
        }
        if (size < 1 || size > 100) {
            throw new IllegalArgumentException("La taille de page doit être comprise entre 1 et 100");
        }
        if (from != null && to != null && from.isAfter(to)) {
            throw new IllegalArgumentException("La date de début doit être <= date de fin");
        }

        Specification<ImportLog> specification = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (villeId != null && !villeId.isBlank()) {
                predicates.add(cb.equal(root.get("villeId"), villeId));
            }
            if (statut != null) {
                predicates.add(cb.equal(root.get("statut"), statut));
            }
            if (from != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("dateFin"), from));
            }
            if (to != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("dateDebut"), to));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Pageable pageable = PageRequest.of(page, size,
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        return importLogRepository.findAll(specification, pageable).map(ImportLogResponse::fromEntity);
    }

    @Transactional(readOnly = true)
    public ImportLogResponse getImportLog(Long id) {
        return importLogRepository.findById(id)
                .map(ImportLogResponse::fromEntity)
                .orElseThrow(() -> ResourceNotFoundException.importLog(id));
    }

    private CityDto fetchCityInfo(String villeId) {
        if (!ms1VerificationEnabled) {
            // Mode dev : créer une ville fictive
            log.warn("MS1 désactivé, utilisation ville fictive pour villeId={}", villeId);
            return new CityDto(Long.parseLong(villeId), "Ville " + villeId, 36.8, 10.2, "TN");
        }

        // Appeler MS1
        try {
            return locationClient.getById(Long.parseLong(villeId));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("villeId doit être numérique : " + villeId);
        }
    }

    private int upsertObservations(String villeId, String villeNom, OpenMeteoArchiveResponse data) {
        int count = 0;

        for (int i = 0; i < data.size(); i++) {
            try {
                LocalDate date = LocalDate.parse(data.time()[i]);

                // Trouver ou créer l'observation
                ObservationMeteo obs = observationRepository
                        .findByVilleIdAndDateObservation(villeId, date)
                        .orElse(new ObservationMeteo());

                obs.setVilleId(villeId);
                obs.setVilleNom(villeNom);
                obs.setDateObservation(date);
                obs.setTempMin(parseDouble(data.temperatureMin()[i]));
                obs.setTempMax(parseDouble(data.temperatureMax()[i]));
                obs.setTempMoy(parseDouble(data.temperatureMean()[i]));
                obs.setPrecipitationMm(parseDouble(data.precipitationSum()[i]));
                obs.setVentMaxKmh(parseDouble(data.windSpeedMax()[i]));
                obs.setSource(SourceDonnees.OPEN_METEO);

                observationRepository.save(obs);
                count++;

            } catch (Exception e) {
                log.warn("Erreur import ligne {} : {}", i, e.getMessage());
            }
        }

        return count;
    }

    private Double parseDouble(String value) {
        if (value == null || value.isBlank() || "null".equals(value)) {
            return null;
        }
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
