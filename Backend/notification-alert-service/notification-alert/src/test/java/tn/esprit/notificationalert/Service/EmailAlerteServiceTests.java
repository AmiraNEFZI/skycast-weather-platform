package tn.esprit.notificationalert.Service;

import org.junit.jupiter.api.Test;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class EmailAlerteServiceTests {

    @Test
    void envoieLeMessageAlaAdresseDuCanalCourrielActif() {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        AbonnementAlerteService abonnements = mock(AbonnementAlerteService.class);
        UUID regleId = UUID.randomUUID();
        when(abonnements.courrielActif(regleId))
                .thenReturn(Optional.of("farmer@example.test"));

        EmailAlerteService service = new EmailAlerteService(
                mailSender,
                abonnements,
                true,
                "no-reply@skycast.local");

        assertTrue(service.envoyerPourRegle(
                regleId,
                "SkyCast — Alerte météo",
                "Température prévue supérieure au seuil."));

        var captor = org.mockito.ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());
        SimpleMailMessage sent = captor.getValue();
        assertArrayEquals(new String[]{"farmer@example.test"}, sent.getTo());
        assertEquals("SkyCast — Alerte météo", sent.getSubject());
        assertEquals("Température prévue supérieure au seuil.", sent.getText());
    }

    @Test
    void neFaitRienSansAbonnementCourrielActif() {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        AbonnementAlerteService abonnements = mock(AbonnementAlerteService.class);
        UUID regleId = UUID.randomUUID();
        when(abonnements.courrielActif(regleId)).thenReturn(Optional.empty());

        EmailAlerteService service = new EmailAlerteService(
                mailSender,
                abonnements,
                true,
                "no-reply@skycast.local");

        assertFalse(service.envoyerPourRegle(regleId, "Alerte", "Texte"));
        verify(mailSender, never()).send(any(SimpleMailMessage.class));
    }
}
