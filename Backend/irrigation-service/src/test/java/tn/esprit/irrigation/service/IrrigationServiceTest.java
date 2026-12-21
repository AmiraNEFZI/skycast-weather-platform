package tn.esprit.irrigation.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.irrigation.dto.IrrigationRequest;
import tn.esprit.irrigation.dto.IrrigationResponse;
import tn.esprit.irrigation.entity.Irrigation;
import tn.esprit.irrigation.entity.Parcelle;
import tn.esprit.irrigation.enums.ModeIrrigation;
import tn.esprit.irrigation.enums.StatutParcelle;
import tn.esprit.irrigation.repository.IrrigationRepository;
import tn.esprit.irrigation.repository.ParcelleRepository;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IrrigationServiceTest {

    @Mock
    private IrrigationRepository irrigationRepository;

    @Mock
    private ParcelleRepository parcelleRepository;

    @Mock
    private BilanHydriqueService bilanHydriqueService;

    @InjectMocks
    private IrrigationService irrigationService;

    private Parcelle parcelleActive;
    private Irrigation irrigationExistante;
    private IrrigationRequest requestValide;

    @BeforeEach
    void setUp() {
        parcelleActive = new Parcelle();
        parcelleActive.setId(1L);
        parcelleActive.setUserId("user-123");
        parcelleActive.setStatut(StatutParcelle.ACTIVE);
        parcelleActive.setDateSemis(LocalDate.of(2024, 10, 1));
        parcelleActive.setDebitPompeM3h(15.0);
        parcelleActive.setSurfaceHa(2.5);
        parcelleActive.setModeIrrigation(ModeIrrigation.GOUTTE);

        irrigationExistante = new Irrigation();
        irrigationExistante.setId(10L);
        irrigationExistante.setParcelle(parcelleActive);
        irrigationExistante.setDateIrrigation(LocalDate.of(2024, 11, 15));
        irrigationExistante.setDureeH(2.0);
        irrigationExistante.setVolumeM3(30.0);
        irrigationExistante.setQuantiteMm(12.0);

        requestValide = new IrrigationRequest(LocalDate.of(2024, 11, 20), 3.0);
    }

    // ==================== TESTS MODIFICATION ====================

    @Test
    void modifier_irrigationValide_retourneIrrigationResponse() {
        when(parcelleRepository.findByIdAndUserId(1L, "user-123")).thenReturn(Optional.of(parcelleActive));
        when(irrigationRepository.findByIdAndParcelleId(10L, 1L)).thenReturn(Optional.of(irrigationExistante));
        when(irrigationRepository.save(any(Irrigation.class))).thenAnswer(i -> i.getArgument(0));

        IrrigationResponse response = irrigationService.modifier(1L, 10L, "user-123", requestValide);

        assertNotNull(response);
        assertEquals(10L, response.id());
        assertEquals(1L, response.parcelleId());
        assertEquals(LocalDate.of(2024, 11, 20), response.dateIrrigation());
        assertEquals(3.0, response.dureeH());
        verify(irrigationRepository).save(any(Irrigation.class));
    }

    @Test
    void modifier_parcelleAutreUser_lance404() {
        when(parcelleRepository.findByIdAndUserId(1L, "autre-user")).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> irrigationService.modifier(1L, 10L, "autre-user", requestValide));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        assertEquals("Parcelle introuvable", ex.getReason());
        verify(irrigationRepository, never()).save(any());
    }

    @Test
    void modifier_dateFuture_lance400() {
        IrrigationRequest requestFutur = new IrrigationRequest(LocalDate.now().plusDays(1), 2.0);
        when(parcelleRepository.findByIdAndUserId(1L, "user-123")).thenReturn(Optional.of(parcelleActive));
        when(irrigationRepository.findByIdAndParcelleId(10L, 1L)).thenReturn(Optional.of(irrigationExistante));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> irrigationService.modifier(1L, 10L, "user-123", requestFutur));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertTrue(ex.getReason().contains("futur"));
        verify(irrigationRepository, never()).save(any());
    }

    @Test
    void modifier_parcelleTerminee_lance409() {
        parcelleActive.setStatut(StatutParcelle.TERMINEE);
        when(parcelleRepository.findByIdAndUserId(1L, "user-123")).thenReturn(Optional.of(parcelleActive));
        when(irrigationRepository.findByIdAndParcelleId(10L, 1L)).thenReturn(Optional.of(irrigationExistante));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> irrigationService.modifier(1L, 10L, "user-123", requestValide));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertTrue(ex.getReason().contains("active"));
        verify(irrigationRepository, never()).save(any());
    }

    @Test
    void modifier_irrigationIntrouvable_lance404() {
        when(parcelleRepository.findByIdAndUserId(1L, "user-123")).thenReturn(Optional.of(parcelleActive));
        when(irrigationRepository.findByIdAndParcelleId(999L, 1L)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> irrigationService.modifier(1L, 999L, "user-123", requestValide));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        assertEquals("Irrigation introuvable", ex.getReason());
        verify(irrigationRepository, never()).save(any());
    }
}
