package tn.esprit.notificationalert.Service;

import org.junit.jupiter.api.Test;
import tn.esprit.notificationalert.Entity.AbonnementAlerte;
import tn.esprit.notificationalert.Entity.CanalNotification;
import tn.esprit.notificationalert.Entity.RegleAlerte;
import tn.esprit.notificationalert.Repository.AbonnementAlerteRepository;
import tn.esprit.notificationalert.Repository.RegleAlerteRepository;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AbonnementAlerteServiceTests {

    private final AbonnementAlerteRepository abonnements =
            mock(AbonnementAlerteRepository.class);
    private final RegleAlerteRepository regles =
            mock(RegleAlerteRepository.class);
    private final UUID regleId = UUID.randomUUID();

    @Test
    void applicationResteActiveParDefautSansPreferenceEnregistree() {
        when(abonnements.findByRegle_IdAndCanal(
                regleId,
                CanalNotification.APPLICATION))
                .thenReturn(Optional.empty());

        AbonnementAlerteService service = service(true);

        assertTrue(service.estActif(regleId, CanalNotification.APPLICATION));
    }

    @Test
    void courrielEstInactifParDefautSansPreferenceEnregistree() {
        when(abonnements.findByRegle_IdAndCanal(
                regleId,
                CanalNotification.COURRIEL))
                .thenReturn(Optional.empty());

        AbonnementAlerteService service = service(true);

        assertFalse(service.estActif(regleId, CanalNotification.COURRIEL));
        assertTrue(service.courrielActif(regleId).isEmpty());
    }

    @Test
    void adresseCourrielEstDisponibleUniquementPourUnAbonnementActif() {
        AbonnementAlerte abonnement = new AbonnementAlerte(null, CanalNotification.COURRIEL);
        abonnement.setCourrielDestinataire("farmer@example.test");
        when(abonnements.findByRegle_IdAndCanal(
                regleId,
                CanalNotification.COURRIEL))
                .thenReturn(Optional.of(abonnement));

        AbonnementAlerteService service = service(true);

        assertEquals("farmer@example.test", service.courrielActif(regleId).orElseThrow());

        abonnement.setActive(false);
        assertTrue(service.courrielActif(regleId).isEmpty());
    }

    @Test
    void courrielActifNExposePasAdresseQuandLeRelaisEstDesactive() {
        AbonnementAlerte abonnement = new AbonnementAlerte(null, CanalNotification.COURRIEL);
        abonnement.setCourrielDestinataire("farmer@example.test");
        when(abonnements.findByRegle_IdAndCanal(
                regleId,
                CanalNotification.COURRIEL))
                .thenReturn(Optional.of(abonnement));

        AbonnementAlerteService service = service(false);

        assertTrue(service.courrielActif(regleId).isEmpty());
    }

    @Test
    void activationCourrielEnregistreAdresseDuCompte() {
        String createurId = "farmer-1";
        RegleAlerte regle = new RegleAlerte();
        when(regles.verrouillerParIdEtCreateur(regleId, createurId))
                .thenReturn(Optional.of(regle));
        when(abonnements.findByRegle_IdAndCanal(
                regleId,
                CanalNotification.COURRIEL))
                .thenReturn(Optional.empty());
        when(abonnements.saveAndFlush(any(AbonnementAlerte.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        AbonnementAlerteService service = service(true);

        service.changerEtat(
                regleId,
                CanalNotification.COURRIEL,
                true,
                createurId,
                "farmer@example.test");

        var captor = org.mockito.ArgumentCaptor.forClass(AbonnementAlerte.class);
        verify(abonnements).saveAndFlush(captor.capture());
        assertEquals("farmer@example.test", captor.getValue().getCourrielDestinataire());
        assertTrue(captor.getValue().isActive());
    }

    @Test
    void activationCourrielEchoueSiLeRelaisEstDesactive() {
        when(regles.verrouillerParIdEtCreateur(regleId, "farmer-1"))
                .thenReturn(Optional.of(new RegleAlerte()));

        AbonnementAlerteService service = service(false);

        assertThrows(org.springframework.web.server.ResponseStatusException.class,
                () -> service.changerEtat(
                        regleId,
                        CanalNotification.COURRIEL,
                        true,
                        "farmer-1",
                        "farmer@example.test"));
        verify(abonnements, never()).saveAndFlush(any(AbonnementAlerte.class));
    }

    private AbonnementAlerteService service(boolean courrielActive) {
        return new AbonnementAlerteService(
                abonnements,
                regles,
                courrielActive);
    }
}
