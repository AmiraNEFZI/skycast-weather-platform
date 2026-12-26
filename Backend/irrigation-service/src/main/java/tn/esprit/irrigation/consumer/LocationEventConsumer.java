package tn.esprit.irrigation.consumer;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Service;
import tn.esprit.irrigation.config.RabbitMQConfig;
import tn.esprit.irrigation.service.ParcelleService;

import java.nio.charset.StandardCharsets;
import java.util.Map;

@Slf4j
@Service
public class LocationEventConsumer {
    private final ParcelleService parcelleService;
    private final ObjectMapper objectMapper;

    public LocationEventConsumer(ParcelleService parcelleService) {
        this.parcelleService = parcelleService;
        this.objectMapper = new ObjectMapper()
                .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    }

    /**
     * Consomme location.deleted : accepte le JSON de MS1 ou un texte brut.
     * JSON attendu : {"cityId":12,"villeId":"12","cityName":"Sfax","occurredAt":"..."}
     * Texte brut : "sfax" ou '"sfax"' (compatibilite tests manuels).
     * Le listener recoit le Message brut : le __TypeId__ de l'emetteur n'est jamais utilise.
     */
    @RabbitListener(queues = RabbitMQConfig.LOCATION_DELETED_QUEUE)
    public void villeSupprimee(Message message) {
        String villeId = message == null ? null : parseVilleId(message.getBody());
        if (villeId == null || villeId.isEmpty()) {
            log.warn("Evenement location.deleted ignore : villeId vide ou invalide");
            return; // Pas d'exception -> message rejete sans requeue
        }
        int n = parcelleService.terminerParVille(villeId);
        log.info("Ville supprimee recue : {} => {} parcelle(s) terminee(s)", villeId, n);
    }

    /**
     * Parse le corps du message : JSON (priorite) ou texte brut.
     * @param body Corps du message RabbitMQ
     * @return villeId extrait, ou null si invalide
     */
    String parseVilleId(byte[] body) {
        if (body == null || body.length == 0) {
            return null;
        }

        String text = new String(body, StandardCharsets.UTF_8).trim();
        if (text.isEmpty()) {
            return null;
        }

        // JSON detecte : commence par '{'
        if (text.startsWith("{")) {
            try {
                Map<String, Object> map = objectMapper.readValue(text, Map.class);
                // Priorite villeId, sinon cityId (converti)
                String villeId = valeurNonVide(map.get("villeId"));
                if (villeId != null) {
                    return villeId;
                }
                String cityId = valeurNonVide(map.get("cityId"));
                if (cityId != null) {
                    return cityId;
                }
                log.warn("JSON location.deleted sans villeId ni cityId : {}", text);
                return null;
            } catch (Exception e) {
                log.warn("JSON location.deleted invalide : {} ({})", text, e.getMessage());
                return null;
            }
        }

        // Texte brut : enlever guillemets englobants si presents
        String cleaned = text;
        if (cleaned.startsWith("\"") && cleaned.endsWith("\"") && cleaned.length() >= 2) {
            cleaned = cleaned.substring(1, cleaned.length() - 1).trim();
        }
        return cleaned.isEmpty() ? null : cleaned;
    }

    private static String valeurNonVide(Object valeur) {
        if (valeur == null) {
            return null;
        }
        String texte = String.valueOf(valeur).trim();
        return texte.isEmpty() ? null : texte;
    }
}
