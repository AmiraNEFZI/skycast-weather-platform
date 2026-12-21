package tn.esprit.irrigation.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tn.esprit.irrigation.dto.AdminParcelleResponse;
import tn.esprit.irrigation.entity.Culture;
import tn.esprit.irrigation.entity.Parcelle;
import tn.esprit.irrigation.enums.ModeIrrigation;
import tn.esprit.irrigation.enums.StatutParcelle;
import tn.esprit.irrigation.enums.TypeSol;
import tn.esprit.irrigation.repository.BilanHydriqueRepository;
import tn.esprit.irrigation.repository.ParcelleRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminParcelleServiceTest {

    @Mock
    private ParcelleRepository parcelleRepository;

    @Mock
    private BilanHydriqueRepository bilanHydriqueRepository;

    @InjectMocks
    private AdminParcelleService adminParcelleService;

    private Parcelle parcelle1;
    private Parcelle parcelle2;
    private Culture culture;

    @BeforeEach
    void setUp() {
        culture = new Culture();
        culture.setId(1L);
        culture.setNom("Tomate");

        parcelle1 = new Parcelle();
        parcelle1.setId(1L);
        parcelle1.setUserId("user-123");
        parcelle1.setNom("Parcelle Nord");
        parcelle1.setVilleId("tunis");
        parcelle1.setLatitude(36.8065);
        parcelle1.setLongitude(10.1815);
        parcelle1.setCulture(culture);
        parcelle1.setSurfaceHa(2.5);
        parcelle1.setDateSemis(LocalDate.of(2024, 10, 1));
        parcelle1.setTypeSol(TypeSol.LIMONEUX);
        parcelle1.setModeIrrigation(ModeIrrigation.GOUTTE);
        parcelle1.setDebitPompeM3h(15.0);
        parcelle1.setStatut(StatutParcelle.ACTIVE);

        parcelle2 = new Parcelle();
        parcelle2.setId(2L);
        parcelle2.setUserId("user-456");
        parcelle2.setNom("Parcelle Sud");
        parcelle2.setVilleId("sfax");
        parcelle2.setLatitude(34.7406);
        parcelle2.setLongitude(10.7603);
        parcelle2.setCulture(culture);
        parcelle2.setSurfaceHa(3.0);
        parcelle2.setDateSemis(LocalDate.of(2024, 9, 15));
        parcelle2.setTypeSol(TypeSol.ARGILEUX);
        parcelle2.setModeIrrigation(ModeIrrigation.ASPERSION);
        parcelle2.setDebitPompeM3h(20.0);
        parcelle2.setStatut(StatutParcelle.TERMINEE);
    }

    @Test
    void listerParcelles_sansFiltre_retourneToutesLesParcelles() {
        when(parcelleRepository.findAllByOrderByIdDesc()).thenReturn(List.of(parcelle1, parcelle2));
        when(bilanHydriqueRepository.findLastBilanByParcelleId(anyLong())).thenReturn(Optional.empty());

        List<AdminParcelleResponse> result = adminParcelleService.listerParcelles(null, null);

        assertEquals(2, result.size());
        assertEquals("user-123", result.get(0).userId());
        assertEquals("user-456", result.get(1).userId());
        verify(parcelleRepository).findAllByOrderByIdDesc();
    }

    @Test
    void listerParcelles_filtreVilleId_retourneParcellesDeLaVille() {
        when(parcelleRepository.findByVilleId("tunis")).thenReturn(List.of(parcelle1));
        when(bilanHydriqueRepository.findLastBilanByParcelleId(anyLong())).thenReturn(Optional.empty());

        List<AdminParcelleResponse> result = adminParcelleService.listerParcelles("tunis", null);

        assertEquals(1, result.size());
        assertEquals("tunis", result.get(0).villeId());
        assertEquals("user-123", result.get(0).userId());
        verify(parcelleRepository).findByVilleId("tunis");
    }

    @Test
    void listerParcelles_filtreStatut_retourneParcellesAvecCeStatut() {
        when(parcelleRepository.findByStatut(StatutParcelle.ACTIVE)).thenReturn(List.of(parcelle1));
        when(bilanHydriqueRepository.findLastBilanByParcelleId(anyLong())).thenReturn(Optional.empty());

        List<AdminParcelleResponse> result = adminParcelleService.listerParcelles(null, StatutParcelle.ACTIVE);

        assertEquals(1, result.size());
        assertEquals(StatutParcelle.ACTIVE, result.get(0).statut());
        verify(parcelleRepository).findByStatut(StatutParcelle.ACTIVE);
    }

    @Test
    void listerParcelles_filtreVilleIdEtStatut_retourneParcellesFiltrees() {
        when(parcelleRepository.findByVilleIdAndStatut("sfax", StatutParcelle.TERMINEE))
                .thenReturn(List.of(parcelle2));
        when(bilanHydriqueRepository.findLastBilanByParcelleId(anyLong())).thenReturn(Optional.empty());

        List<AdminParcelleResponse> result = adminParcelleService.listerParcelles("sfax", StatutParcelle.TERMINEE);

        assertEquals(1, result.size());
        assertEquals("sfax", result.get(0).villeId());
        assertEquals(StatutParcelle.TERMINEE, result.get(0).statut());
        assertEquals("user-456", result.get(0).userId());
        verify(parcelleRepository).findByVilleIdAndStatut("sfax", StatutParcelle.TERMINEE);
    }

    @Test
    void listerParcelles_villeIdVide_retourneToutesLesParcelles() {
        when(parcelleRepository.findAllByOrderByIdDesc()).thenReturn(List.of(parcelle1, parcelle2));
        when(bilanHydriqueRepository.findLastBilanByParcelleId(anyLong())).thenReturn(Optional.empty());

        List<AdminParcelleResponse> result = adminParcelleService.listerParcelles("", null);

        assertEquals(2, result.size());
        verify(parcelleRepository).findAllByOrderByIdDesc();
    }

    @Test
    void adminParcelleResponse_contientUserId() {
        when(parcelleRepository.findAllByOrderByIdDesc()).thenReturn(List.of(parcelle1));
        when(bilanHydriqueRepository.findLastBilanByParcelleId(anyLong())).thenReturn(Optional.empty());

        List<AdminParcelleResponse> result = adminParcelleService.listerParcelles(null, null);

        AdminParcelleResponse response = result.get(0);
        assertNotNull(response.userId());
        assertEquals("user-123", response.userId());
        assertEquals("Parcelle Nord", response.nom());
        assertEquals("Tomate", response.cultureNom());
    }
}
