package tn.esprit.weatherhistory.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.test.context.ActiveProfiles;
import tn.esprit.weatherhistory.consumer.LocationEventConsumer;
import tn.esprit.weatherhistory.dto.ClimatologieMensuelleResponse;
import tn.esprit.weatherhistory.dto.EvolutionResponse;
import tn.esprit.weatherhistory.dto.ImportLogResponse;
import tn.esprit.weatherhistory.dto.IndicateursClimatiquesResponse;
import tn.esprit.weatherhistory.dto.ObservationRequest;
import tn.esprit.weatherhistory.dto.ObservationResponse;
import tn.esprit.weatherhistory.dto.RecordsClimatiquesResponse;
import tn.esprit.weatherhistory.entity.ImportLog;
import tn.esprit.weatherhistory.entity.ImportLog.StatutImport;
import tn.esprit.weatherhistory.entity.ObservationMeteo;
import tn.esprit.weatherhistory.event.LocationDeletedEvent;
import tn.esprit.weatherhistory.exception.ConflitException;
import tn.esprit.weatherhistory.exception.ResourceNotFoundException;
import tn.esprit.weatherhistory.repository.ImportLogRepository;
import tn.esprit.weatherhistory.repository.ObservationMeteoRepository;

import java.time.Instant;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
class WeatherHistoryIntegrationTest {

    @Autowired
    private ObservationService observationService;

    @Autowired
    private AnalysisService analysisService;

    @Autowired
    private ImportService importService;

    @Autowired
    private LocationEventConsumer locationEventConsumer;

    @Autowired
    private ObservationMeteoRepository observationRepository;

    @Autowired
    private ImportLogRepository importLogRepository;

    @BeforeEach
    void nettoyerLaBase() {
        observationRepository.deleteAll();
        importLogRepository.deleteAll();
    }

    @Test
    void crudEtRechercheDesObservations() {
        ObservationResponse creee = observationService.create(request("6", "Sfax", LocalDate.of(2024, 12, 25), 8.5, 18.2));
        assertEquals("Sfax", creee.villeNom());
        assertEquals(13.35, creee.tempMoy());

        assertEquals(1, observationService.getAll("6", LocalDate.of(2024, 12, 1),
                LocalDate.of(2024, 12, 31), 0, 20).getTotalElements());

        observationService.update(creee.id(), request("6", "Sfax", LocalDate.of(2024, 12, 25), 9.0, 19.0));
        assertEquals(9.0, observationService.getById(creee.id()).tempMin());

        observationService.delete(creee.id());
        assertThrows(ResourceNotFoundException.class, () -> observationService.getById(creee.id()));
    }

    @Test
    void doublonVilleDateRefuseEnConflit() {
        ObservationResponse premiere =
                observationService.create(request("6", "Sfax", LocalDate.of(2024, 12, 25), 8.5, 18.2));
        assertThrows(ConflitException.class, () ->
                observationService.create(request("6", "Sfax", LocalDate.of(2024, 12, 25), 7.0, 17.0)));

        ObservationResponse seconde =
                observationService.create(request("6", "Sfax", LocalDate.of(2024, 12, 26), 9.0, 19.0));
        assertThrows(ConflitException.class, () -> observationService.update(
                seconde.id(), request("6", "Sfax", premiere.dateObservation(), 9.0, 19.0)));
    }

    @Test
    void rechercheAvecFiltresOptionnels() {
        observationService.create(request("6", "Sfax", LocalDate.of(2024, 12, 25), 8.5, 18.2));

        assertEquals(1, observationService.getAll(null, null, null, 0, 20).getTotalElements());
        assertEquals(1, observationService.getAll("6", null, null, 0, 20).getTotalElements());
        assertEquals(0, observationService.getAll("7", null, null, 0, 20).getTotalElements());
        assertEquals(1, observationService.getAll(null,
                LocalDate.of(2024, 12, 1), LocalDate.of(2024, 12, 31), 0, 20).getTotalElements());
        assertEquals(0, observationService.getAll(null,
                LocalDate.of(2025, 1, 1), LocalDate.of(2025, 1, 31), 0, 20).getTotalElements());
    }

    @Test
    void locationDeletedSupprimeLesObservationsDeLaVille() {
        observationService.create(request("6", "Sfax", LocalDate.of(2024, 12, 25), 8.5, 18.2));
        observationService.create(request("6", "Sfax", LocalDate.of(2024, 12, 26), 9.0, 19.0));
        observationService.create(request("7", "Sousse", LocalDate.of(2024, 12, 25), 10.0, 20.0));

        locationEventConsumer.handleLocationDeleted(
                new LocationDeletedEvent(6L, "6", "Sfax", Instant.now()));

        assertTrue(observationRepository.findByVilleIdAndDateObservationBetweenOrderByDateObservationAsc(
                "6", LocalDate.of(2024, 1, 1), LocalDate.of(2024, 12, 31)).isEmpty());
        assertEquals(1, observationRepository.countByVilleIdAndDateObservationBetween(
                "7", LocalDate.of(2024, 1, 1), LocalDate.of(2024, 12, 31)));
    }

    @Test
    void locationDeletedUtiliseCityIdSiVilleIdAbsent() {
        observationService.create(request("12", "Bizerte", LocalDate.of(2024, 12, 25), 8.0, 17.0));

        locationEventConsumer.handleLocationDeleted(
                new LocationDeletedEvent(12L, null, "Bizerte", Instant.now()));

        assertTrue(observationRepository.findAll().isEmpty());
    }

    @Test
    void statistiquesEtSeriesTemporelles() {
        observationService.create(request("6", "Sfax", LocalDate.of(2024, 12, 25), 8.5, 18.2));
        observationService.create(request("6", "Sfax", LocalDate.of(2024, 12, 26), 9.5, 19.5));

        assertEquals(2, observationService.getTemperatures("6",
                LocalDate.of(2024, 12, 1), LocalDate.of(2024, 12, 31)).serie().size());
        assertEquals(1.0, observationService.getPluie("6",
                LocalDate.of(2024, 12, 1), LocalDate.of(2024, 12, 31)).cumulTotalMm());
        assertEquals(25.3, observationService.getVent("6",
                LocalDate.of(2024, 12, 1), LocalDate.of(2024, 12, 31)).ventMaxAbsolu());
    }

    @Test
    void evolutionAgregeeParJourSemaineEtMois() {
        observationService.create(request("6", "Sfax", LocalDate.of(2024, 1, 1), 8.0, 18.0, 5.0, 20.0, 60.0));
        observationService.create(request("6", "Sfax", LocalDate.of(2024, 1, 2), 10.0, 20.0, 3.0, 30.0, 70.0));
        observationService.create(request("6", "Sfax", LocalDate.of(2024, 2, 10), 5.0, 15.0, 0.0, 10.0, 50.0));

        EvolutionResponse jour = analysisService.getEvolution("6",
                LocalDate.of(2024, 1, 1), LocalDate.of(2024, 2, 29), EvolutionResponse.Granularite.DAY);
        assertEquals(3, jour.serie().size());
        assertEquals("2024-01-01", jour.serie().get(0).label());
        assertEquals(13.0, jour.serie().get(0).tempMoyenne());
        assertEquals(5.0, jour.serie().get(0).precipitationTotale());
        assertEquals(1, jour.serie().get(0).nbObservations());

        EvolutionResponse semaine = analysisService.getEvolution("6",
                LocalDate.of(2024, 1, 1), LocalDate.of(2024, 2, 29), EvolutionResponse.Granularite.WEEK);
        assertEquals(2, semaine.serie().size());
        assertEquals("2024-W01", semaine.serie().get(0).label());
        assertEquals(2, semaine.serie().get(0).nbObservations());
        assertEquals(14.0, semaine.serie().get(0).tempMoyenne());
        assertEquals(8.0, semaine.serie().get(0).precipitationTotale());
        assertEquals(25.0, semaine.serie().get(0).ventMaxMoyen());
        assertEquals("2024-W06", semaine.serie().get(1).label());
        assertEquals(1, semaine.serie().get(1).nbObservations());

        EvolutionResponse mois = analysisService.getEvolution("6",
                LocalDate.of(2024, 1, 1), LocalDate.of(2024, 2, 29), EvolutionResponse.Granularite.MONTH);
        assertEquals(2, mois.serie().size());
        assertEquals("2024-01", mois.serie().get(0).label());
        assertEquals(LocalDate.of(2024, 1, 1), mois.serie().get(0).dateDebut());
        assertEquals(LocalDate.of(2024, 1, 31), mois.serie().get(0).dateFin());
        assertEquals(8.0, mois.serie().get(0).precipitationTotale());
        assertEquals("2024-02", mois.serie().get(1).label());
        assertEquals(1, mois.serie().get(1).nbObservations());
    }

    @Test
    void climatologieMensuelleCalculeLesNormalesParMois() {
        observationService.create(request("6", "Sfax", LocalDate.of(2023, 1, 15), 5.0, 15.0, 10.0, 20.0, 60.0));
        observationService.create(request("6", "Sfax", LocalDate.of(2023, 1, 16), 4.0, 14.0, 5.0, 25.0, 70.0));
        observationService.create(request("6", "Sfax", LocalDate.of(2024, 1, 10), 6.0, 16.0, 20.0, 30.0, 80.0));
        observationService.create(request("6", "Sfax", LocalDate.of(2024, 7, 10), 20.0, 35.0, 0.0, 10.0, 40.0));
        observationService.create(request("6", "Sfax", LocalDate.of(2024, 7, 11), 22.0, 38.0, 2.0, 15.0, 45.0));

        ClimatologieMensuelleResponse climatologie = analysisService.getClimatologie(
                "6", LocalDate.of(2023, 1, 1), LocalDate.of(2024, 12, 31));

        assertEquals(2, climatologie.nbAnnees());
        assertEquals(5, climatologie.nbObservations());
        assertEquals(12, climatologie.mois().size());
        assertEquals("Juillet", climatologie.moisPlusChaud());
        assertEquals("Janvier", climatologie.moisPlusFroid());
        assertEquals("Janvier", climatologie.moisPlusPluvieux());
        assertEquals("Juillet", climatologie.moisPlusSec());

        ClimatologieMensuelleResponse.MoisClimatologie janvier = climatologie.mois().get(0);
        assertEquals(3, janvier.nbObservations());
        assertEquals(2, janvier.nbAnneesObservees());
        assertEquals(5.0, janvier.tempMinMoyenne());
        assertEquals(15.0, janvier.tempMaxMoyenne());
        assertEquals(10.0, janvier.tempMoyenne());
        assertEquals(17.5, janvier.precipitationMoyenneMm());
        assertEquals(1.5, janvier.nbJoursPluieMoyen());
        assertEquals(25.0, janvier.ventMaxMoyenKmh());
        assertEquals(70.0, janvier.humiditeMoyennePct());

        ClimatologieMensuelleResponse.MoisClimatologie fevrier = climatologie.mois().get(1);
        assertEquals("Février", fevrier.libelle());
        assertEquals(0, fevrier.nbObservations());
        assertNull(fevrier.tempMoyenne());
        assertNull(fevrier.precipitationMoyenneMm());

        ClimatologieMensuelleResponse.MoisClimatologie juillet = climatologie.mois().get(6);
        assertEquals(2, juillet.nbObservations());
        assertEquals(1, juillet.nbAnneesObservees());
        assertEquals(2.0, juillet.precipitationMoyenneMm());
        assertEquals(1.0, juillet.nbJoursPluieMoyen());
        assertEquals(28.75, juillet.tempMoyenne());
    }

    @Test
    void recordsClimatiquesConserventLaDateLaPlusAncienneEnCasDEgalite() {
        observationService.create(request("6", "Sfax", LocalDate.of(2024, 1, 1), 8.0, 40.0, 0.0, 100.0, 60.0));
        observationService.create(request("6", "Sfax", LocalDate.of(2024, 1, 2), 7.0, 40.0, 50.0, 80.0, 70.0));
        observationService.create(request("6", "Sfax", LocalDate.of(2024, 1, 3), -2.0, 25.0, 10.0, 40.0, 95.0));

        RecordsClimatiquesResponse records = analysisService.getRecords("6");

        assertEquals(3, records.nbObservations());
        assertEquals(LocalDate.of(2024, 1, 1), records.dateDebut());
        assertEquals(LocalDate.of(2024, 1, 3), records.dateFin());
        assertEquals(LocalDate.of(2024, 1, 1), records.tempMaxRecord().date());
        assertEquals(40.0, records.tempMaxRecord().valeur());
        assertEquals(LocalDate.of(2024, 1, 3), records.tempMinRecord().date());
        assertEquals(-2.0, records.tempMinRecord().valeur());
        assertEquals(LocalDate.of(2024, 1, 2), records.pluieMaxRecord().date());
        assertEquals(50.0, records.pluieMaxRecord().valeur());
        assertEquals(LocalDate.of(2024, 1, 1), records.ventMaxRecord().date());
        assertEquals(LocalDate.of(2024, 1, 3), records.humiditeMaxRecord().date());

        assertThrows(ResourceNotFoundException.class, () -> analysisService.getRecords("inconnue"));
    }

    @Test
    void indicateursAgroClimatiquesEtSeriesConsecutives() {
        observationService.create(request("6", "Sfax", LocalDate.of(2024, 6, 1), 21.0, 36.0, 0.0, 10.0, 50.0));
        observationService.create(request("6", "Sfax", LocalDate.of(2024, 6, 2), 22.0, 37.0, 0.0, 10.0, 50.0));
        observationService.create(request("6", "Sfax", LocalDate.of(2024, 6, 3), 19.0, 34.0, 25.0, 10.0, 50.0));
        // 2024-06-04 manquant : les séries consécutives doivent être interrompues
        observationService.create(request("6", "Sfax", LocalDate.of(2024, 6, 5), -1.0, 10.0, 0.0, 10.0, 50.0));
        observationService.create(request("6", "Sfax", LocalDate.of(2024, 6, 6), 0.0, 9.0, 1.0, 10.0, 50.0));

        IndicateursClimatiquesResponse indicateurs = analysisService.getIndicateurs(
                "6", LocalDate.of(2024, 6, 1), LocalDate.of(2024, 6, 30));

        assertEquals(5, indicateurs.nbObservations());
        assertEquals(3, indicateurs.joursEte());
        assertEquals(3, indicateurs.joursChauds());
        assertEquals(2, indicateurs.joursTresChauds());
        assertEquals(2, indicateurs.nuitsTropicales());
        assertEquals(1, indicateurs.joursGel());
        assertEquals(2, indicateurs.joursPluvieux());
        assertEquals(1, indicateurs.joursFortePluie());
        assertEquals(3, indicateurs.joursSecs());
        assertEquals(2, indicateurs.plusLongueSecheresseJours());
        assertEquals(1, indicateurs.plusLonguePeriodePluvieuseJours());
        assertEquals(2, indicateurs.plusLongueVagueChaleurJours());
        assertEquals(54.5, indicateurs.degresJoursCroissanceBase10());
    }

    @Test
    void exportCsvAvecFiltreEtEchappement() {
        observationService.create(request("6", "Sfax, Sud", LocalDate.of(2024, 1, 1), 8.0, 18.0));
        observationService.create(request("6", "Sfax, Sud", LocalDate.of(2024, 1, 2), 9.0, 19.0));
        observationService.create(request("7", "Sousse", LocalDate.of(2024, 1, 1), 10.0, 20.0));

        String csv = observationService.exporterCsv("6", null, null);
        String[] lignes = csv.split("\r\n");
        assertEquals(3, lignes.length);
        assertTrue(lignes[0].startsWith("date_observation,ville_id,ville_nom,"));
        assertTrue(lignes[1].contains("\"Sfax, Sud\""));
        assertTrue(lignes[1].contains(",MANUEL"));
        assertTrue(lignes[2].startsWith("2024-01-02,6,"));

        String filtre = observationService.exporterCsv("6", LocalDate.of(2024, 1, 2), null);
        assertEquals(2, filtre.split("\r\n").length);
        assertTrue(filtre.contains("2024-01-02"));

        assertThrows(ResourceNotFoundException.class,
                () -> observationService.exporterCsv("inconnue", null, null));
        assertThrows(IllegalArgumentException.class,
                () -> observationService.exporterCsv("6", LocalDate.of(2024, 2, 1), LocalDate.of(2024, 1, 1)));
    }

    @Test
    void journalDesImportsEstFiltrableEtPagine() {
        ImportLog janvier = logImport("6", LocalDate.of(2024, 1, 1), LocalDate.of(2024, 1, 31),
                StatutImport.SUCCESS, 31);
        ImportLog fevrier = logImport("6", LocalDate.of(2024, 2, 1), LocalDate.of(2024, 2, 29),
                StatutImport.FAILED, 0);
        ImportLog mars = logImport("7", LocalDate.of(2024, 3, 1), LocalDate.of(2024, 3, 31),
                StatutImport.PARTIAL, 10);
        janvier = importLogRepository.save(janvier);
        fevrier = importLogRepository.save(fevrier);
        mars = importLogRepository.save(mars);

        Page<ImportLogResponse> tous = importService.getImportLogs(null, null, null, null, 0, 20);
        assertEquals(3, tous.getTotalElements());

        Page<ImportLogResponse> parVille = importService.getImportLogs("6", null, null, null, 0, 20);
        assertEquals(2, parVille.getTotalElements());

        Page<ImportLogResponse> echecs = importService.getImportLogs(null, StatutImport.FAILED, null, null, 0, 20);
        assertEquals(1, echecs.getTotalElements());
        assertEquals(fevrier.getId(), echecs.getContent().get(0).id());

        // Chevauchement de [2024-01-15, 2024-02-15] : janvier et février, pas mars
        Page<ImportLogResponse> chevauchement = importService.getImportLogs(
                null, null, LocalDate.of(2024, 1, 15), LocalDate.of(2024, 2, 15), 0, 20);
        assertEquals(2, chevauchement.getTotalElements());

        Page<ImportLogResponse> pagine = importService.getImportLogs(null, null, null, null, 0, 2);
        assertEquals(3, pagine.getTotalElements());
        assertEquals(2, pagine.getContent().size());
        assertEquals(mars.getId(), pagine.getContent().get(0).id());

        ImportLogResponse detail = importService.getImportLog(janvier.getId());
        assertEquals("SUCCESS", detail.statut().name());
        assertEquals(31, detail.nbLignes());
        assertNotNull(detail.createdAt());

        assertThrows(ResourceNotFoundException.class, () -> importService.getImportLog(999_999L));
        assertThrows(IllegalArgumentException.class,
                () -> importService.getImportLogs(null, null, null, null, 0, 0));
    }

    private ImportLog logImport(String villeId, LocalDate debut, LocalDate fin,
                                StatutImport statut, int nbLignes) {
        ImportLog log = new ImportLog();
        log.setVilleId(villeId);
        log.setDateDebut(debut);
        log.setDateFin(fin);
        log.setStatut(statut);
        log.setNbLignes(nbLignes);
        log.setMessage("Import " + statut);
        return log;
    }

    private static ObservationRequest request(String villeId, String villeNom, LocalDate date,
                                              double tempMin, double tempMax) {
        return request(villeId, villeNom, date, tempMin, tempMax, 0.5, 25.3, 65.0);
    }

    private static ObservationRequest request(String villeId, String villeNom, LocalDate date,
                                              double tempMin, double tempMax,
                                              double precipitation, double vent, double humidite) {
        return new ObservationRequest(
                villeId,
                villeNom,
                date,
                tempMin,
                tempMax,
                (tempMin + tempMax) / 2,
                precipitation,
                vent,
                humidite,
                ObservationMeteo.SourceDonnees.MANUEL
        );
    }
}
