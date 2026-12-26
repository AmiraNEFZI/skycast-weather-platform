package tn.esprit.irrigation.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.irrigation.dto.ParcelleRequest;
import tn.esprit.irrigation.entity.Culture;
import tn.esprit.irrigation.enums.ModeIrrigation;
import tn.esprit.irrigation.enums.TypeSol;
import tn.esprit.irrigation.repository.BilanHydriqueRepository;
import tn.esprit.irrigation.repository.CultureRepository;
import tn.esprit.irrigation.repository.IrrigationRepository;
import tn.esprit.irrigation.repository.ParcelleRepository;
import tn.esprit.irrigation.util.SecurityUtil;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ParcelleServiceValidationTest {

    @Mock
    private ParcelleRepository parcelleRepository;
    
    @Mock
    private CultureRepository cultureRepository;
    
    @Mock
    private BilanHydriqueRepository bilanHydriqueRepository;
    
    @Mock
    private IrrigationRepository irrigationRepository;

    @Mock
    private SecurityUtil securityUtil;
    
    @Mock
    private VilleService villeService;
    
    @InjectMocks
    private ParcelleService parcelleService;

    private Culture tomate;
    private ParcelleRequest request;

    @BeforeEach
    void setUp() {
        tomate = new Culture();
        tomate.setId(1L);
        tomate.setNom("Tomate");
        tomate.setKcInitial(0.6);
        tomate.setKcMilieu(1.15);
        tomate.setKcFin(0.8);
        tomate.setDureeInitialeJ(30);
        tomate.setDureeDevJ(40);
        tomate.setDureeMilieuJ(40);
        tomate.setDureeFinJ(25);
        tomate.setProfondeurRacinesM(0.7);
        tomate.setFractionStress(0.5);

        request = new ParcelleRequest();
        request.setNom("Parcelle Test");
        request.setVilleId("ville1");
        request.setLatitude(36.8);
        request.setLongitude(10.2);
        request.setCultureId(1L);
        request.setSurfaceHa(0.5);
        request.setTypeSol(TypeSol.SABLEUX);
        request.setModeIrrigation(ModeIrrigation.GOUTTE);
        request.setDebitPompeM3h(30.0);
    }

    @Test
    void testCreationAvecDateSemisFuture_DoitEchouer() {
        // Given : date de semis dans le futur
        request.setDateSemis(LocalDate.of(2099, 1, 1));
        // Pas besoin de mocker cultureRepository car la validation se fait AVANT

        // When & Then
        ResponseStatusException exception = assertThrows(ResponseStatusException.class, () -> {
            parcelleService.creer("user1", request);
        });

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        assertEquals("La date de semis ne peut pas être dans le futur", exception.getReason());
    }

    @Test
    void testCreationAvecDateSemisAujourdhui_DoitReussir() {
        // Given : date de semis aujourd'hui
        request.setDateSemis(LocalDate.now());
        when(cultureRepository.findById(1L)).thenReturn(Optional.of(tomate));
        when(securityUtil.nomAffichage()).thenReturn("Test User");
        when(villeService.resoudre("ville1", null)).thenReturn(new VilleInfo("ville1", "Ville Test", 36.8, 10.2));
        when(parcelleRepository.save(any())).thenAnswer(invocation -> {
            var parcelle = invocation.getArgument(0);
            return parcelle;
        });

        // When
        var result = parcelleService.creer("user1", request);

        // Then
        assertNotNull(result);
        assertEquals("Parcelle Test", result.nom());
        assertEquals(42.0, result.reserveUtileMm()); // SABLEUX (60) × 0.7
    }

    @Test
    void testCreationAvecDateSemisPassee_DoitReussir() {
        // Given : date de semis il y a 20 jours
        request.setDateSemis(LocalDate.now().minusDays(20));
        when(cultureRepository.findById(1L)).thenReturn(Optional.of(tomate));
        when(securityUtil.nomAffichage()).thenReturn("Test User");
        when(villeService.resoudre("ville1", null)).thenReturn(new VilleInfo("ville1", "Ville Test", 36.8, 10.2));
        when(parcelleRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        // When
        var result = parcelleService.creer("user1", request);

        // Then
        assertNotNull(result);
        assertEquals(20L, result.jourCycle());
    }

    @Test
    void testCreationAvecCultureIntrouvable_DoitRetourner404() {
        // Given : culture inexistante
        request.setDateSemis(LocalDate.now());
        when(cultureRepository.findById(999L)).thenReturn(Optional.empty());
        request.setCultureId(999L);

        // When & Then
        ResponseStatusException exception = assertThrows(ResponseStatusException.class, () -> {
            parcelleService.creer("user1", request);
        });

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        assertTrue(exception.getReason().contains("Culture introuvable"));
    }
}
