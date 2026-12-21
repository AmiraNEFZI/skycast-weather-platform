package tn.esprit.irrigation.client;

import feign.FeignException;
import feign.RetryableException;
import feign.codec.DecodeException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tn.esprit.irrigation.client.dto.PrevisionHoraireDto;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Façade métier pour MS3 (forecast-service).
 * Transforme les appels Feign en règle métier : probabilité de pluie max sur 24h.
 * Dégradation gracieuse : retourne null en cas d'erreur (jamais d'exception).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ForecastClient {

    private final ForecastFeignClient feignClient;

    @Value("${ms3.enabled:false}")
    private boolean enabled;

    /**
     * Récupère la probabilité de pluie maximale dans les prochaines 24h pour une ville.
     * Retourne null si MS3 est désactivé ou en cas d'erreur.
     */
    public Integer probaPluie24h(String villeId) {
        if (!enabled) {
            log.debug("MS3 désactivé, probabilité de pluie indisponible");
            return null;
        }

        try {
            List<PrevisionHoraireDto> forecasts = feignClient.horaires(villeId);
            
            if (forecasts == null || forecasts.isEmpty()) {
                log.debug("MS3 : aucune prévision pour villeId={}", villeId);
                return null;
            }

            // Filtrer les prévisions des 24 prochaines heures
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime limite = now.plusHours(24);
            LocalDateTime heureMoins1 = now.minusHours(1);  // tolérance d'1h dans le passé
            
            List<PrevisionHoraireDto> forecastsFiltrees = forecasts.stream()
                    .filter(f -> {
                        try {
                            LocalDateTime dateHeure = LocalDateTime.parse(f.dateHeure(), 
                                    DateTimeFormatter.ISO_LOCAL_DATE_TIME);
                            return !dateHeure.isBefore(heureMoins1) && !dateHeure.isAfter(limite);
                        } catch (Exception e) {
                            log.debug("Date non parsable : {}", f.dateHeure());
                            return false;
                        }
                    })
                    .toList();

            // Si aucune date exploitable, prendre les 24 premiers éléments
            List<PrevisionHoraireDto> aTraiter = forecastsFiltrees.isEmpty() 
                    ? forecasts.stream().limit(24).toList() 
                    : forecastsFiltrees;

            if (aTraiter.isEmpty()) {
                return null;
            }

            // Calculer le max de probabilitePluie
            double maxProba = aTraiter.stream()
                    .map(PrevisionHoraireDto::probabilitePluie)
                    .filter(p -> p != null)
                    .mapToDouble(Integer::doubleValue)
                    .max()
                    .orElse(0.0);

            int result = (int) Math.round(maxProba);
            log.info("MS3 : probabilité pluie 24h pour villeId={} : {}% (sur {} prévisions)", 
                    villeId, result, aTraiter.size());
            return result;

        } catch (FeignException.NotFound e) {
            log.warn("MS3 : ville {} inconnue (404)", villeId);
            return null;
        } catch (FeignException.ServiceUnavailable | RetryableException e) {
            log.warn("MS3 : service indisponible pour villeId={} : {}", villeId, e.getMessage());
            return null;
        } catch (DecodeException e) {
            log.warn("MS3 : réponse JSON illisible pour villeId={} : {}", villeId, e.getMessage());
            return null;
        } catch (FeignException e) {
            if (e.getMessage() != null && e.getMessage().contains("Load balancer does not have available server")) {
                log.warn("MS3 : aucune instance disponible dans Eureka");
            } else {
                log.warn("MS3 : erreur Feign pour villeId={} : {}", villeId, e.getMessage());
            }
            return null;
        } catch (Exception e) {
            log.warn("MS3 : erreur inattendue pour villeId={} : {}", villeId, e.getMessage());
            return null;
        }
    }
}
