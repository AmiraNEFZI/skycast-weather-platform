package tn.esprit.irrigation.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tn.esprit.irrigation.client.ForecastClient;
import tn.esprit.irrigation.dto.DecisionResponse;
import tn.esprit.irrigation.entity.BilanHydrique;
import tn.esprit.irrigation.entity.Culture;
import tn.esprit.irrigation.entity.Parcelle;
import tn.esprit.irrigation.entity.RestrictionIrrigation;
import tn.esprit.irrigation.enums.ModeIrrigation;
import tn.esprit.irrigation.enums.StatutParcelle;
import tn.esprit.irrigation.enums.TypeSol;
import tn.esprit.irrigation.repository.BilanHydriqueRepository;
import tn.esprit.irrigation.repository.IrrigationRepository;
import tn.esprit.irrigation.repository.ParcelleRepository;
import tn.esprit.irrigation.repository.RestrictionIrrigationRepository;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DecisionServiceTest {

    @Mock
    private ParcelleRepository parcelleRepository;
    
    @Mock
    private BilanHydriqueRepository bilanHydriqueRepository;
    
    @Mock
    private IrrigationRepository irrigationRepository;
    
    @Mock
    private RestrictionIrrigationRepository restrictionRepository;
    
    @Mock
    private ForecastClient forecastClient;
    
    @InjectMocks
    private DecisionService decisionService;

    private Parcelle parcelle;
    private Culture culture;

    @BeforeEach
    void setUp() {
        culture = new Culture();
        culture.setId(1L);
        culture.setNom("Tomate");
        culture.setKcInitial(0.6);
        culture.setKcMilieu(1.15);
        culture.setKcFin(0.8);
        culture.setDureeInitialeJ(30);
        culture.setDureeDevJ(40);
        culture.setDureeMilieuJ(40);
        culture.setDureeFinJ(25);
        culture.setProfondeurRacinesM(0.7);
        culture.setFractionStress(0.5);

        parcelle = new Parcelle();
        parcelle.setId(1L);
        parcelle.setUserId("user1");
        parcelle.setVilleId("ville1");
        parcelle.setNom("Parcelle Test");
        parcelle.setLatitude(36.8);
        parcelle.setLongitude(10.2);
        parcelle.setSurfaceHa(0.5);
        parcelle.setDateSemis(LocalDate.now().minusDays(80));
        parcelle.setTypeSol(TypeSol.SABLEUX);
        parcelle.setModeIrrigation(ModeIrrigation.GOUTTE);
        parcelle.setDebitPompeM3h(30.0);
        parcelle.setReserveUtileMm(42.0);
        parcelle.setStatut(StatutParcelle.ACTIVE);
        parcelle.setCulture(culture);
    }

    @Test
    void testDecisionRestreint() {
        // Given : restriction active
        RestrictionIrrigation restriction = new RestrictionIrrigation();
        restriction.setId(1L);
        restriction.setVilleId("ville1");
        restriction.setDateDebut(LocalDate.now().minusDays(2));
        restriction.setDateFin(LocalDate.now().plusDays(5));
        restriction.setMotif("Sécheresse");
        restriction.setCreePar("admin");

        when(parcelleRepository.findByIdAndUserId(eq(1L), eq("user1")))
                .thenReturn(Optional.of(parcelle));
        when(bilanHydriqueRepository.findLastBilanByParcelleId(eq(1L)))
                .thenReturn(Optional.empty());
        lenient().when(forecastClient.probaPluie24h(eq("ville1")))
                .thenReturn(null); // MS3 indisponible (mais non appelé si restriction active)
        when(restrictionRepository.findActivesAt(eq("ville1"), any(LocalDate.class)))
                .thenReturn(List.of(restriction));

        // When
        DecisionResponse decision = decisionService.decider(1L, "user1");

        // Then
        assertEquals("RESTREINT", decision.decision());
        assertEquals("NON_REQUISE", decision.prevision(), "prevision doit être NON_REQUISE quand restriction active (météo non appelée)");
        assertNull(decision.probabilitePluie(), "probabilitePluie doit être null");
        assertNotNull(decision.restriction());
        assertEquals("Sécheresse", decision.restriction().motif());
        assertTrue(decision.message().contains("interdite"));
    }

    @Test
    void testDecisionPasBesoin() {
        // Given : réserve au-dessus du seuil (21 mm)
        BilanHydrique dernierBilan = new BilanHydrique();
        dernierBilan.setReserveMm(30.0);
        dernierBilan.setDateBilan(LocalDate.now().minusDays(1));

        when(parcelleRepository.findByIdAndUserId(eq(1L), eq("user1")))
                .thenReturn(Optional.of(parcelle));
        when(bilanHydriqueRepository.findLastBilanByParcelleId(eq(1L)))
                .thenReturn(Optional.of(dernierBilan));
        when(irrigationRepository.findByParcelleIdAndDateIrrigationGreaterThanEqual(eq(1L), any(LocalDate.class)))
                .thenReturn(Collections.emptyList());
        when(forecastClient.probaPluie24h(eq("ville1")))
                .thenReturn(null); // MS3 indisponible
        lenient().when(restrictionRepository.findActivesAt(eq("ville1"), any(LocalDate.class)))
                .thenReturn(Collections.emptyList());

        // When
        DecisionResponse decision = decisionService.decider(1L, "user1");

        // Then
        assertEquals("PAS_BESOIN", decision.decision());
        assertEquals("INDISPONIBLE", decision.prevision(), "prevision doit être INDISPONIBLE quand MS3 est off");
        assertNull(decision.probabilitePluie());
        assertEquals(30.0, decision.reserveMm());
        assertEquals(21.0, decision.seuilMm());
        assertTrue(decision.tauxRemplissage() > 50);
    }

    @Test
    void testDecisionAttendrePluie() {
        // Given : réserve basse mais pluie annoncée (proba 80%)
        BilanHydrique dernierBilan = new BilanHydrique();
        dernierBilan.setReserveMm(15.0); // Entre 25% RU (10.5) et seuil (21)
        dernierBilan.setDateBilan(LocalDate.now().minusDays(1));

        when(parcelleRepository.findByIdAndUserId(eq(1L), eq("user1")))
                .thenReturn(Optional.of(parcelle));
        when(bilanHydriqueRepository.findLastBilanByParcelleId(eq(1L)))
                .thenReturn(Optional.of(dernierBilan));
        when(irrigationRepository.findByParcelleIdAndDateIrrigationGreaterThanEqual(eq(1L), any(LocalDate.class)))
                .thenReturn(Collections.emptyList());
        lenient().when(restrictionRepository.findActivesAt(eq("ville1"), any(LocalDate.class)))
                .thenReturn(Collections.emptyList());
        when(forecastClient.probaPluie24h(eq("ville1")))
                .thenReturn(80);

        // When
        DecisionResponse decision = decisionService.decider(1L, "user1");

        // Then
        assertEquals("ATTENDRE_PLUIE", decision.decision());
        assertEquals("DISPONIBLE", decision.prevision());
        assertEquals(80, decision.probabilitePluie());
        assertTrue(decision.message().contains("Attendre"));
    }

    @Test
    void testDecisionIrriguerAvecPrevisionIndisponible() {
        // Given : réserve basse, MS3 indisponible (proba = null)
        BilanHydrique dernierBilan = new BilanHydrique();
        dernierBilan.setReserveMm(16.17); // Sous le seuil (21)
        dernierBilan.setDateBilan(LocalDate.now().minusDays(1));

        when(parcelleRepository.findByIdAndUserId(eq(1L), eq("user1")))
                .thenReturn(Optional.of(parcelle));
        when(bilanHydriqueRepository.findLastBilanByParcelleId(eq(1L)))
                .thenReturn(Optional.of(dernierBilan));
        when(irrigationRepository.findByParcelleIdAndDateIrrigationGreaterThanEqual(eq(1L), any(LocalDate.class)))
                .thenReturn(Collections.emptyList());
        lenient().when(restrictionRepository.findActivesAt(eq("ville1"), any(LocalDate.class)))
                .thenReturn(Collections.emptyList());
        when(forecastClient.probaPluie24h(eq("ville1")))
                .thenReturn(null);

        // When
        DecisionResponse decision = decisionService.decider(1L, "user1");

        // Then
        assertEquals("IRRIGUER", decision.decision());
        assertEquals("INDISPONIBLE", decision.prevision(), "prevision doit être INDISPONIBLE quand MS3 retourne null");
        assertNull(decision.probabilitePluie(), "probabilitePluie doit être null");
        
        // Besoin = 42 - 16.17 = 25.83 mm
        assertEquals(25.83, decision.besoinMm(), 0.1);
        
        // Volume = 25.83 × 0.5 × 10 / 0.9 = 143.5 m³
        assertEquals(143.5, decision.volumeM3(), 1.0);
        
        // Durée = 143.5 / 30 = 4.8 h
        assertEquals(4.8, decision.dureeH(), 0.1);
        
        assertEquals("10h-16h", decision.fenetre());
        assertFalse(decision.repartirSur2Jours());
    }

    @Test
    void testDecisionIrriguerSansRestrictionReserveBasse() {
        // Given : réserve sous seuil, pas de restriction, prévision indisponible
        BilanHydrique dernierBilan = new BilanHydrique();
        dernierBilan.setReserveMm(18.0); // Sous le seuil (21 mm)
        dernierBilan.setDateBilan(LocalDate.now().minusDays(1));

        when(parcelleRepository.findByIdAndUserId(eq(1L), eq("user1")))
                .thenReturn(Optional.of(parcelle));
        when(bilanHydriqueRepository.findLastBilanByParcelleId(eq(1L)))
                .thenReturn(Optional.of(dernierBilan));
        when(irrigationRepository.findByParcelleIdAndDateIrrigationGreaterThanEqual(eq(1L), any(LocalDate.class)))
                .thenReturn(Collections.emptyList());
        lenient().when(restrictionRepository.findActivesAt(eq("ville1"), any(LocalDate.class)))
                .thenReturn(Collections.emptyList());
        when(forecastClient.probaPluie24h(eq("ville1")))
                .thenReturn(null);

        // When
        DecisionResponse decision = decisionService.decider(1L, "user1");

        // Then
        assertEquals("IRRIGUER", decision.decision(), "Doit recommander IRRIGUER car réserve < seuil");
        assertEquals("INDISPONIBLE", decision.prevision(), "prevision doit être INDISPONIBLE");
        assertNull(decision.probabilitePluie());
        assertEquals(18.0, decision.reserveMm());
        assertEquals(21.0, decision.seuilMm());
        assertNotNull(decision.besoinMm());
        assertNotNull(decision.volumeM3());
        assertNotNull(decision.dureeH());
    }
}
