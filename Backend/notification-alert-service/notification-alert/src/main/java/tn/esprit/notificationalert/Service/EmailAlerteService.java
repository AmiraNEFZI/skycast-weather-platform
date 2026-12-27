package tn.esprit.notificationalert.Service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class EmailAlerteService {

    private final JavaMailSender mailSender;
    private final AbonnementAlerteService abonnements;
    private final boolean active;
    private final String expediteur;

    public EmailAlerteService(
            JavaMailSender mailSender,
            AbonnementAlerteService abonnements,
            @Value("${app.notifications.email.enabled:false}") boolean active,
            @Value("${app.notifications.email.from:no-reply@skycast.local}")
            String expediteur) {
        this.mailSender = mailSender;
        this.abonnements = abonnements;
        this.active = active;
        this.expediteur = expediteur;
    }

    public boolean envoyerPourRegle(
            UUID regleId,
            String sujet,
            String contenu) {

        if (!active) {
            return false;
        }

        String destinataire = abonnements.courrielActif(regleId)
                .orElse(null);
        if (destinataire == null) {
            return false;
        }

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(expediteur);
        message.setTo(destinataire);
        message.setSubject(sujet);
        message.setText(contenu);
        mailSender.send(message);
        return true;
    }
}
