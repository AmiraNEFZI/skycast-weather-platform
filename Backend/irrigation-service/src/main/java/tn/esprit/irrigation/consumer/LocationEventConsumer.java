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
     * Consomme location.deleted : accepte JSON ou texte brut.
     * JSON attendu : {"cityId":12,"villeId":"sfax","cityName":"Sfax","occurredAt":"..."}
     * Texte brut : "sfax" ou '"sfax"' (compatibilité tests manuels).
     */
    @RabbitListener(queues = RabbitMQConfig.LOCATION_DELETED_QUEUE)
    public void villeSupprimee(Message message) {
        String villeId = parseVilleId(message.getBody());
        if (villeId == null || villeId.isEmpty()) {
            log.warn("Événement location.deleted ignoré : villeId vide ou invalide");
            return; // Pas d'exception → message rejeté sans requeue
        }
        int n = parcelleService.terminerParVille(villeId);
        log.info("===== Ville supprimée reçue : {} => {} parcelle(s) terminée(s) =====", villeId, n);
    }

    /**
     * Parse le corps du message : JSON (priorité) ou texte brut.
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

        // JSON détecté : commence par '{'
        if (text.startsWith("{")) {
            try {
                Map<String, Object> map = objectMapper.readValue(text, Map.class);
                // Priorité villeId (String), sinon cityId (converti)
                Object villeIdObj = map.get("villeId");
                if (villeIdObj instanceof String s && !s.isEmpty()) {
                    return s;
                }
                Object cityIdObj = map.get("cityId");
                if (cityIdObj != null) {
                    return cityIdObj.toString();
                }
                log.warn("JSON location.deleted sans villeId ni cityId : {}", text);
                return null;
            } catch (Exception e) {
                log.warn("JSON location.deleted invalide : {} ({})", text, e.getMessage());
                return null;
            }
        }

        // Texte brut : enlever guillemets englobants si présents
        String cleaned = text;
        if (cleaned.startsWith("\"") && cleaned.endsWith("\"") && cleaned.length() >= 2) {
            cleaned = cleaned.substring(1, cleaned.length() - 1).trim();
        }
        return cleaned.isEmpty() ? null : cleaned;
    }
}
