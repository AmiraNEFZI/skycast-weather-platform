package tn.esprit.irrigation.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.irrigation.dto.RestrictionRequest;
import tn.esprit.irrigation.dto.RestrictionResponse;
import tn.esprit.irrigation.entity.RestrictionIrrigation;
import tn.esprit.irrigation.enums.StatutParcelle;
import tn.esprit.irrigation.event.IrrigationEventPublisher;
import tn.esprit.irrigation.repository.ParcelleRepository;
import tn.esprit.irrigation.repository.RestrictionIrrigationRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RestrictionServiceTest {

    @Mock
    private RestrictionIrrigationRepository restrictionRepository;

    @Mock
    private ParcelleRepository parcelleRepository;

    @Mock
    private IrrigationEventPublisher eventPublisher;

    @Mock
    private VilleService villeService;

    @InjectMocks
    private RestrictionService restrictionService;

    @Test
    void creerAvecDebutHierRetourne400SansEnregistrerNiPublier() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> restrictionService.creer(request(LocalDate.now().minusDays(1), LocalDate.now().plusDays(1), "Restriction"),
                        "admin")
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        assertEquals("La date de début ne peut pas être dans le passé", exception.getReason());
        verifyNoInteractions(restrictionRepository, parcelleRepository, eventPublisher, villeService);
    }

    @Test
    void creerAvecDebutAujourdhuiReussit() {
        RestrictionResponse response = creer(LocalDate.now(), LocalDate.now().plusDays(1));

        assertEquals(LocalDate.now(), response.dateDebut());
        verify(eventPublisher).publierRestriction(any(), any(), any(), any(), any(), any(), anyList());
    }

    @Test
    void creerAvecDebutDemainReussit() {
        RestrictionResponse response = creer(LocalDate.now().plusDays(1), LocalDate.now().plusDays(2));

        assertEquals(LocalDate.now().plusDays(1), response.dateDebut());
        verify(eventPublisher).publierRestriction(any(), any(), any(), any(), any(), any(), anyList());
    }

    @Test
    void modifierRestrictionEnCoursSansChangerDebutReussit() {
        LocalDate debutPasse = LocalDate.now().minusDays(3);
        RestrictionIrrigation restriction = restriction(debutPasse, LocalDate.now().plusDays(1), "Ancien motif");
        when(restrictionRepository.findById(1L)).thenReturn(Optional.of(restriction));
        when(villeService.resoudre("12", "Sfax")).thenReturn(new VilleInfo("12", "Sfax", null, null));
        when(restrictionRepository.existsByVilleIdIgnoreCaseAndDateDebutAndDateFinAndIdNot(
                "12", debutPasse, LocalDate.now().plusDays(2), 1L)).thenReturn(false);
        when(restrictionRepository.save(any(RestrictionIrrigation.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        RestrictionResponse response = restrictionService.modifier(
                1L, request(debutPasse, LocalDate.now().plusDays(2), "Nouveau motif")
        );

        assertEquals(debutPasse, response.dateDebut());
        assertEquals("Nouveau motif", response.motif());
        verify(restrictionRepository).save(restriction);
        verify(eventPublisher).publierRestrictionMiseAJour(
                1L, "12", "Sfax", debutPasse, LocalDate.now().plusDays(2), "Nouveau motif");
    }

    @Test
    void supprimerPublieEvenementDeSuppression() {
        RestrictionIrrigation restriction = restriction(LocalDate.now(), LocalDate.now().plusDays(3), "Motif");
        when(restrictionRepository.findById(1L)).thenReturn(Optional.of(restriction));

        restrictionService.supprimer(1L);

        verify(restrictionRepository).delete(restriction);
        verify(eventPublisher).publierRestrictionSupprimee(1L, "12");
    }

    @Test
    void supprimerRestrictionIntrouvableRetourne404SansPublier() {
        when(restrictionRepository.findById(99L)).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> restrictionService.supprimer(99L)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void modifierEnChangeantDebutVersPasseRetourne400() {
        RestrictionIrrigation restriction = restriction(LocalDate.now(), LocalDate.now().plusDays(3), "Motif");
        when(restrictionRepository.findById(1L)).thenReturn(Optional.of(restriction));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> restrictionService.modifier(
                        1L, request(LocalDate.now().minusDays(1), LocalDate.now().plusDays(3), "Motif modifié")
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        assertEquals("La date de début ne peut pas être dans le passé", exception.getReason());
        verify(restrictionRepository, never()).save(any());
        verifyNoInteractions(villeService, eventPublisher, parcelleRepository);
    }

    private RestrictionResponse creer(LocalDate dateDebut, LocalDate dateFin) {
        when(villeService.resoudre("12", "Sfax")).thenReturn(new VilleInfo("12", "Sfax", null, null));
        when(restrictionRepository.existsByVilleIdIgnoreCaseAndDateDebutAndDateFin(
                anyString(), any(LocalDate.class), any(LocalDate.class))).thenReturn(false);
        when(restrictionRepository.save(any(RestrictionIrrigation.class))).thenAnswer(invocation -> {
            RestrictionIrrigation saved = invocation.getArgument(0);
            saved.setId(1L);
            return saved;
        });
        when(parcelleRepository.findByVilleIdAndStatut("12", StatutParcelle.ACTIVE)).thenReturn(List.of());

        return restrictionService.creer(request(dateDebut, dateFin, "Restriction"), "admin");
    }

    private RestrictionRequest request(LocalDate dateDebut, LocalDate dateFin, String motif) {
        return new RestrictionRequest("12", "Sfax", dateDebut, dateFin, motif);
    }

    private RestrictionIrrigation restriction(LocalDate dateDebut, LocalDate dateFin, String motif) {
        RestrictionIrrigation restriction = new RestrictionIrrigation();
        restriction.setId(1L);
        restriction.setVilleId("12");
        restriction.setVilleNom("Sfax");
        restriction.setDateDebut(dateDebut);
        restriction.setDateFin(dateFin);
        restriction.setMotif(motif);
        restriction.setCreePar("admin");
        return restriction;
    }
}
