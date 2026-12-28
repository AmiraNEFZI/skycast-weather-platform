package tn.esprit.notificationalert.Service;

import org.junit.jupiter.api.Test;
import tn.esprit.notificationalert.Entity.AlertePubliqueVille;
import tn.esprit.notificationalert.Entity.RegleAlerte;
import tn.esprit.notificationalert.Repository.AlertePubliqueVilleRepository;
import tn.esprit.notificationalert.Repository.RegleAlerteRepository;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LocationDeletedServiceTests {

    private final RegleAlerteRepository regles =
            mock(RegleAlerteRepository.class);
    private final AlertePubliqueVilleRepository alertes =
            mock(AlertePubliqueVilleRepository.class);
    private final LocationDeletedService service =
            new LocationDeletedService(regles, alertes);

    @Test
    void supprimeLesReglesEtAlertesPubliquesDeLaVille() {
        RegleAlerte regle = mock(RegleAlerte.class);
        AlertePubliqueVille alerte = new AlertePubliqueVille(7L, "HEATWAVE");
        when(regles.findAllByLocalisationId(7L)).thenReturn(List.of(regle));
        when(alertes.findAllByCityId(7L)).thenReturn(List.of(alerte));

        LocationDeletedService.ResultatSuppressionVille resultat =
                service.supprimerPourVille(7L);

        assertEquals(1, resultat.reglesSupprimees());
        assertEquals(1, resultat.alertesPubliquesSupprimees());
        verify(regles).deleteAll(List.of(regle));
        verify(alertes).deleteAll(List.of(alerte));
    }

    @Test
    void suppressionEstIdempotenteQuandLaVilleNAPlusDeDonnees() {
        when(regles.findAllByLocalisationId(99L)).thenReturn(List.of());
        when(alertes.findAllByCityId(99L)).thenReturn(List.of());

        LocationDeletedService.ResultatSuppressionVille resultat =
                service.supprimerPourVille(99L);

        assertEquals(0, resultat.reglesSupprimees());
        assertEquals(0, resultat.alertesPubliquesSupprimees());
        verify(alertes, never()).deleteAll(org.mockito.ArgumentMatchers.anyList());
    }
}
