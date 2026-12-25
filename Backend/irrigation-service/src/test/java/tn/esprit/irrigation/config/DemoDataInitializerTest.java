package tn.esprit.irrigation.config;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import tn.esprit.irrigation.entity.Culture;
import tn.esprit.irrigation.entity.Irrigation;
import tn.esprit.irrigation.entity.Parcelle;
import tn.esprit.irrigation.entity.RestrictionIrrigation;
import tn.esprit.irrigation.repository.CultureRepository;
import tn.esprit.irrigation.repository.IrrigationRepository;
import tn.esprit.irrigation.repository.ParcelleRepository;
import tn.esprit.irrigation.repository.RestrictionIrrigationRepository;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
class DemoDataInitializerTest {

    @Mock
    private ParcelleRepository parcelleRepository;

    @Mock
    private IrrigationRepository irrigationRepository;

    @Mock
    private RestrictionIrrigationRepository restrictionRepository;

    @Mock
    private CultureRepository cultureRepository;

    @InjectMocks
    private DemoDataInitializer initializer;

    private Culture tomate;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(initializer, "ownerId", "demo-farmer");
        ReflectionTestUtils.setField(initializer, "ownerName", "Agriculteur démo");
        ReflectionTestUtils.setField(initializer, "cityIdsStr", "1,2,3,4");

        tomate = new Culture();
        tomate.setId(1L);
        tomate.setNom("Tomate");
        tomate.setProfondeurRacinesM(0.7);
    }

    @Test
    void run_premierPassage_cree4Parcelles12Irrigations2Restrictions() {
        // Arrange
        List<Culture> cultures = Arrays.asList(tomate, createPommeDeTerre(), createMais(), createBle());
        
        // Premier appel findAll() retourne vide, puis retourne les parcelles créées
        Parcelle p1 = createParcelle("[DEMO] Tomates – Tunis");
        p1.setId(1L);
        Parcelle p2 = createParcelle("[DEMO] Pommes de terre – Sousse");
        p2.setId(2L);
        Parcelle p3 = createParcelle("[DEMO] Maïs – Sfax");
        p3.setId(3L);
        Parcelle p4 = createParcelle("[DEMO] Blé – Monastir");
        p4.setId(4L);
        
        when(parcelleRepository.findAll())
                .thenReturn(Collections.emptyList())  // 1er appel: vérif "[DEMO] Tomates – Tunis"
                .thenReturn(Collections.emptyList())  // 2ème appel: vérif "[DEMO] Pommes de terre – Sousse"
                .thenReturn(Collections.emptyList())  // 3ème appel: vérif "[DEMO] Maïs – Sfax"
                .thenReturn(Collections.emptyList())  // 4ème appel: vérif "[DEMO] Blé – Monastir"
                .thenReturn(Arrays.asList(p1, p2, p3, p4));  // 5ème appel: récupérer pour créer irrigations
        
        // Retourner la liste de cultures à chaque appel (appelé 4 fois pour vérifier chaque culture)
        when(cultureRepository.findAll()).thenAnswer(invocation -> cultures);
        
        // Faire retourner des Parcelles avec ID pour permettre la création d'irrigations
        when(parcelleRepository.save(any(Parcelle.class))).thenAnswer(invocation -> {
            Parcelle p = invocation.getArgument(0);
            p.setId(System.currentTimeMillis()); // Simuler un ID généré
            return p;
        });
        
        when(irrigationRepository.findByParcelleIdOrderByDateIrrigationDesc(anyLong()))
                .thenReturn(Collections.emptyList());
        when(restrictionRepository.findAll()).thenReturn(Collections.emptyList());

        // Act
        initializer.run();

        // Assert
        verify(parcelleRepository, times(4)).save(any(Parcelle.class));
        verify(irrigationRepository, times(12)).save(any(Irrigation.class));
        verify(restrictionRepository, times(2)).save(any(RestrictionIrrigation.class));
    }

    @Test
    void run_secondPassage_neCreRien() {
        // Arrange - Parcelles déjà existantes
        Parcelle p1 = createParcelle("[DEMO] Tomates – Tunis");
        Parcelle p2 = createParcelle("[DEMO] Pommes de terre – Sousse");
        Parcelle p3 = createParcelle("[DEMO] Maïs – Sfax");
        Parcelle p4 = createParcelle("[DEMO] Blé – Monastir");
        
        when(parcelleRepository.findAll()).thenReturn(Arrays.asList(p1, p2, p3, p4));
        lenient().when(cultureRepository.findAll()).thenReturn(Collections.singletonList(tomate));
        
        // Les parcelles ont déjà des irrigations
        when(irrigationRepository.findByParcelleIdOrderByDateIrrigationDesc(anyLong()))
                .thenReturn(Collections.singletonList(new Irrigation()));
        
        RestrictionIrrigation r1 = new RestrictionIrrigation();
        r1.setMotif("[DEMO] Restriction préventive – Tunis");
        r1.setVilleId("1");
        RestrictionIrrigation r2 = new RestrictionIrrigation();
        r2.setMotif("[DEMO] Ancienne restriction – Sousse");
        r2.setVilleId("2");
        when(restrictionRepository.findAll()).thenReturn(Arrays.asList(r1, r2));

        // Act
        initializer.run();

        // Assert - Aucune nouvelle création
        verify(parcelleRepository, never()).save(any(Parcelle.class));
        verify(irrigationRepository, never()).save(any(Irrigation.class));
        verify(restrictionRepository, never()).save(any(RestrictionIrrigation.class));
    }

    @Test
    void run_parcelleExistanteAutreProprietaire_miseAJourProprietaire() {
        // Arrange
        Parcelle existante = createParcelle("[DEMO] Tomates – Tunis");
        existante.setUserId("autre-user");
        existante.setProprietaireNom("Autre nom");

        when(parcelleRepository.findAll()).thenReturn(Collections.singletonList(existante));
        when(cultureRepository.findAll()).thenReturn(Arrays.asList(tomate, createPommeDeTerre(), createMais(), createBle()));
        when(irrigationRepository.findByParcelleIdOrderByDateIrrigationDesc(anyLong()))
                .thenReturn(Collections.singletonList(new Irrigation()));
        when(restrictionRepository.findAll()).thenReturn(Collections.emptyList());

        // Act
        initializer.run();

        // Assert - 1 mise à jour + 3 créations
        verify(parcelleRepository, times(4)).save(any(Parcelle.class));
    }

    @Test
    void run_exceptionRepository_neLevePasException() {
        // Arrange
        when(parcelleRepository.findAll()).thenThrow(new RuntimeException("DB error"));

        // Act & Assert - Ne doit pas lever d'exception
        initializer.run();
        
        verify(parcelleRepository, never()).save(any());
    }

    @Test
    void run_cultureManquante_parcelleIgnoree() {
        // Arrange - Cultures incomplètes
        Parcelle p1 = createParcelle("[DEMO] Tomates – Tunis");
        p1.setId(1L);
        
        when(parcelleRepository.findAll())
                .thenReturn(Collections.emptyList())  // 1er appel: vérifier si parcelles existent
                .thenReturn(Collections.singletonList(p1));  // 2ème appel: récupérer pour créer irrigations
        
        when(cultureRepository.findAll()).thenReturn(Collections.singletonList(tomate));
        
        // Faire retourner des Parcelles avec ID pour permettre la création d'irrigations
        when(parcelleRepository.save(any(Parcelle.class))).thenAnswer(invocation -> {
            Parcelle p = invocation.getArgument(0);
            p.setId(System.currentTimeMillis()); // Simuler un ID généré
            return p;
        });
        
        when(irrigationRepository.findByParcelleIdOrderByDateIrrigationDesc(anyLong()))
                .thenReturn(Collections.emptyList());
        when(restrictionRepository.findAll()).thenReturn(Collections.emptyList());

        // Act
        initializer.run();

        // Assert - Seulement 1 parcelle créée (Tomate)
        verify(parcelleRepository, times(1)).save(any(Parcelle.class));
        verify(irrigationRepository, times(3)).save(any(Irrigation.class));
    }

    private Parcelle createParcelle(String nom) {
        Parcelle p = new Parcelle();
        p.setId(1L);
        p.setNom(nom);
        p.setUserId("demo-farmer");
        p.setProprietaireNom("Agriculteur démo");
        p.setCulture(tomate);
        p.setDebitPompeM3h(30.0);
        p.setSurfaceHa(1.0);
        p.setModeIrrigation(tn.esprit.irrigation.enums.ModeIrrigation.GOUTTE);
        return p;
    }

    private Culture createPommeDeTerre() {
        Culture c = new Culture();
        c.setId(2L);
        c.setNom("Pomme de terre");
        c.setProfondeurRacinesM(0.5);
        return c;
    }

    private Culture createMais() {
        Culture c = new Culture();
        c.setId(3L);
        c.setNom("Maïs");
        c.setProfondeurRacinesM(0.8);
        return c;
    }

    private Culture createBle() {
        Culture c = new Culture();
        c.setId(4L);
        c.setNom("Blé");
        c.setProfondeurRacinesM(1.0);
        return c;
    }
}
