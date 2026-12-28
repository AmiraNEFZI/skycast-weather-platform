package tn.esprit.irrigation.event;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;
import tn.esprit.irrigation.config.RabbitMQConfig;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
public class IrrigationEventPublisher {

    public static final String RK_BILAN = "irrigation.bilan.computed";
    public static final String RK_RESERVE_LOW = "irrigation.reserve.low";
    public static final String RK_RESTRICTION = "irrigation.restriction.published";
    public static final String RK_RESTRICTION_UPDATED = "irrigation.restriction.updated";
    public static final String RK_RESTRICTION_DELETED = "irrigation.restriction.deleted";

    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;

    public IrrigationEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
        this.objectMapper = new ObjectMapper();
        this.objectMapper.findAndRegisterModules(); // Support LocalDate, Instant, etc.
        this.objectMapper.disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS); // ISO-8601 format
    }

    public void publierReserveBasse(String userId, Long parcelleId, String nomParcelle,
                                    double reserveMm, double seuilMm, int tauxRemplissage, LocalDate date) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("userId", userId);
        payload.put("parcelleId", parcelleId);
        payload.put("nomParcelle", nomParcelle);
        payload.put("reserveMm", reserveMm);
        payload.put("seuilMm", seuilMm);
        payload.put("tauxRemplissage", tauxRemplissage);
        payload.put("date", date);
        payload.put("occurredAt", Instant.now().toString());
        publier(RK_RESERVE_LOW, payload);
    }

    public void publierRestriction(Long restrictionId, String villeId, String villeNom, LocalDate dateDebut, LocalDate dateFin,
                                   String motif, List<String> userIds) {
        Map<String, Object> payload = payloadRestriction(restrictionId, villeId, villeNom, dateDebut, dateFin, motif);
        payload.put("userIds", userIds);
        publier(RK_RESTRICTION, payload);
    }

    /**
     * Publie la mise à jour d'une restriction. Routing key distincte de la création pour que
     * MS5 ne recrée pas de notifications en double ; MS1 met à jour sa projection locale.
     */
    public void publierRestrictionMiseAJour(Long restrictionId, String villeId, String villeNom,
                                             LocalDate dateDebut, LocalDate dateFin, String motif) {
        Map<String, Object> payload = payloadRestriction(restrictionId, villeId, villeNom, dateDebut, dateFin, motif);
        publier(RK_RESTRICTION_UPDATED, payload);
    }

    /**
     * Publie la suppression d'une restriction ; MS1 supprime sa projection locale.
     */
    public void publierRestrictionSupprimee(Long restrictionId, String villeId) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("restrictionId", restrictionId);
        payload.put("villeId", villeId);
        payload.put("occurredAt", Instant.now().toString());
        publier(RK_RESTRICTION_DELETED, payload);
    }

    private Map<String, Object> payloadRestriction(Long restrictionId, String villeId, String villeNom,
                                                   LocalDate dateDebut, LocalDate dateFin, String motif) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("restrictionId", restrictionId);
        payload.put("villeId", villeId);
        payload.put("villeNom", villeNom);
        payload.put("dateDebut", dateDebut);
        payload.put("dateFin", dateFin);
        payload.put("motif", motif);
        payload.put("occurredAt", Instant.now().toString());
        return payload;
    }

    public void publierBilan(Long parcelleId, String userId, String villeId, String villeNom, String culture, LocalDate date,
                             double et0Mm, double pluieMm, double etcMm, double irrigationMm,
                             double reserveMm, int tauxRemplissage) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("parcelleId", parcelleId);
        payload.put("userId", userId);
        payload.put("villeId", villeId);
        payload.put("villeNom", villeNom);  // Ajouté pour MS5/MS7
        payload.put("culture", culture);
        payload.put("date", date);
        payload.put("et0Mm", et0Mm);
        payload.put("pluieMm", pluieMm);
        payload.put("etcMm", etcMm);
        payload.put("irrigationMm", irrigationMm);
        payload.put("reserveMm", reserveMm);
        payload.put("tauxRemplissage", tauxRemplissage);
        payload.put("occurredAt", Instant.now().toString());
        publier(RK_BILAN, payload);
    }

    /**
     * Publie un événement JSON sur RabbitMQ avec content-type application/json.
     * Ne lève jamais d'exception : MS2 reste autonome si RabbitMQ est arrêté.
     */
    private void publier(String routingKey, Map<String, Object> payload) {
        try {
            String json = objectMapper.writeValueAsString(payload);
            MessageProperties props = new MessageProperties();
            props.setContentType("application/json");
            props.setContentEncoding("UTF-8");
            Message message = MessageBuilder.withBody(json.getBytes(StandardCharsets.UTF_8))
                    .andProperties(props)
                    .build();
            rabbitTemplate.send(RabbitMQConfig.EXCHANGE, routingKey, message);
            log.info("Événement envoyé à RabbitMQ [{}] : {}", routingKey, json);
        } catch (Exception e) {
            log.warn("RabbitMQ indisponible, événement ignoré [{}] : {}", routingKey, e.getMessage());
        }
    }
}
