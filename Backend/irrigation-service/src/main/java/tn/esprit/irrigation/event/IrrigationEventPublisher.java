package tn.esprit.irrigation.event;

import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;
import tn.esprit.irrigation.config.RabbitMQConfig;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
public class IrrigationEventPublisher {

    public static final String RK_BILAN = "irrigation.bilan.computed";
    public static final String RK_RESERVE_LOW = "irrigation.reserve.low";
    public static final String RK_RESTRICTION = "irrigation.restriction.published";

    private final RabbitTemplate rabbitTemplate;

    public IrrigationEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void publierReserveBasse(String userId, Long parcelleId, String nomParcelle,
                                    double reserveMm, double seuilMm, int tauxRemplissage, LocalDate date) {
        publier(RK_RESERVE_LOW, json("userId", userId, "parcelleId", parcelleId, "nomParcelle", nomParcelle,
                "reserveMm", reserveMm, "seuilMm", seuilMm, "tauxRemplissage", tauxRemplissage, "date", date));
    }

    public void publierRestriction(Long restrictionId, String villeId, LocalDate dateDebut, LocalDate dateFin,
                                   String motif, List<String> userIds) {
        publier(RK_RESTRICTION, json("restrictionId", restrictionId, "villeId", villeId, "dateDebut", dateDebut,
                "dateFin", dateFin, "motif", motif, "userIds", userIds));
    }

    public void publierBilan(Long parcelleId, String userId, String villeId, String culture, LocalDate date,
                             double et0Mm, double pluieMm, double etcMm, double irrigationMm,
                             double reserveMm, int tauxRemplissage) {
        publier(RK_BILAN, json("parcelleId", parcelleId, "userId", userId, "villeId", villeId, "culture", culture,
                "date", date, "et0Mm", et0Mm, "pluieMm", pluieMm, "etcMm", etcMm,
                "irrigationMm", irrigationMm, "reserveMm", reserveMm, "tauxRemplissage", tauxRemplissage));
    }

    /** Publie sans jamais lever d'exception : MS2 reste autonome si RabbitMQ est arrêté. */
    public void publier(String routingKey, String message) {
        try {
            rabbitTemplate.convertAndSend(RabbitMQConfig.EXCHANGE, routingKey, message);
            log.info("Événement envoyé à RabbitMQ [{}] : {}", routingKey, message);
        } catch (Exception e) {
            log.warn("RabbitMQ indisponible, événement ignoré [{}] : {}", routingKey, e.getMessage());
        }
    }

    // ---- construction JSON minimale (clé, valeur, clé, valeur, ...) ----
    static String json(Object... kv) {
        StringBuilder sb = new StringBuilder("{");
        for (int i = 0; i < kv.length; i += 2) {
            if (i > 0) sb.append(',');
            sb.append('"').append(kv[i]).append("\":").append(val(kv[i + 1]));
        }
        return sb.append('}').toString();
    }

    private static String val(Object v) {
        if (v == null) return "null";
        if (v instanceof Double d && (d.isNaN() || d.isInfinite())) return "null";
        if (v instanceof Number || v instanceof Boolean) return v.toString();
        if (v instanceof Collection<?> c) {
            return c.stream().map(IrrigationEventPublisher::val).collect(Collectors.joining(",", "[", "]"));
        }
        String s = v.toString().replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
        return "\"" + s + "\"";
    }
}
