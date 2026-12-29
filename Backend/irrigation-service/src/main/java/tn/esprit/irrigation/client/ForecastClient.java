package tn.esprit.irrigation.client;

import feign.FeignException;
import feign.RetryableException;
import feign.codec.DecodeException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tn.esprit.irrigation.client.dto.PrevisionHoraireDto;
import tn.esprit.irrigation.client.dto.PrevisionQuotidienneDto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Façade métier pour MS3 (forecast-service).
 * Transforme les appels Feign en règle métier : probabilité de pluie max sur l'horizon de décision.
 * Les prévisions quotidiennes sont utilisées en priorité, les horaires servent de repli.
 * Dégradation gracieuse : retourne null en cas d'erreur (jamais d'exception).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ForecastClient {

    private final ForecastFeignClient feignClient;

    @Value("${ms3.enabled:false}")
    private boolean enabled;

    /** Fenêtre de réflexion de la décision d'irrigation, en heures. */
    @Value("${irrigation.proba-pluie.horizon-heures:72}")
    private int horizonHeures;

    /**
     * Récupère la probabilité de pluie maximale sur l'horizon de décision pour une ville.
     * Retourne null si MS3 est désactivé ou en cas d'erreur.
     */
    public Integer probaPluie(String villeId) {
        if (!enabled) {
            log.debug("MS3 désactivé, probabilité de pluie indisponible");
            return null;
        }

        Integer proba = probaPluieQuotidienne(villeId);
        if (proba != null) {
            return proba;
        }
        return probaPluieHoraires(villeId);
    }

    /** Maximum des probabilités journalières des jours couverts par l'horizon. */
    private Integer probaPluieQuotidienne(String villeId) {
        try {
            List<PrevisionQuotidienneDto> previsions = feignClient.quotidiennes(villeId);

            if (previsions == null || previsions.isEmpty()) {
                log.debug("MS3 : aucune prévision quotidienne pour villeId={}", villeId);
                return null;
            }

            LocalDate debut = LocalDate.now();
            LocalDate fin = debut.plusDays(Math.max(1, (horizonHeures + 23) / 24));

            List<PrevisionQuotidienneDto> exploitables = previsions.stream()
                    .filter(p -> {
                        try {
                            LocalDate date = LocalDate.parse(p.date(), DateTimeFormatter.ISO_LOCAL_DATE);
                            return !date.isBefore(debut) && !date.isAfter(fin);
                        } catch (Exception e) {
                            log.debug("Date non parsable : {}", p.date());
                            return false;
                        }
                    })
                    .toList();

            Integer maxProba = exploitables.stream()
                    .map(PrevisionQuotidienneDto::probabilitePluie)
                    .filter(p -> p != null)
                    .max(Integer::compareTo)
                    .orElse(null);

            if (maxProba == null) {
                log.debug("MS3 : prévisions quotidiennes sans probabilité de pluie pour villeId={}", villeId);
                return null;
            }

            log.info("MS3 : probabilité pluie {}h pour villeId={} : {}% (max sur {} prévisions quotidiennes)",
                    horizonHeures, villeId, maxProba, exploitables.size());
            return maxProba;

        } catch (FeignException.NotFound e) {
            log.debug("MS3 : prévisions quotidiennes introuvables pour villeId={} (404)", villeId);
            return null;
        } catch (Exception e) {
            log.warn("MS3 : prévisions quotidiennes indisponibles pour villeId={} : {}", villeId, e.getMessage());
            return null;
        }
    }

    /** Repli : maximum des probabilités horaires dans la fenêtre [now-1h, now+horizon]. */
    private Integer probaPluieHoraires(String villeId) {
        try {
            List<PrevisionHoraireDto> forecasts = feignClient.horaires(villeId);
            
            if (forecasts == null || forecasts.isEmpty()) {
                log.debug("MS3 : aucune prévision pour villeId={}", villeId);
                return null;
            }

            // Filtrer les prévisions de l'horizon de décision
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime limite = now.plusHours(horizonHeures);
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

            // Si aucune date exploitable, prendre les éléments de l'horizon
            List<PrevisionHoraireDto> aTraiter = forecastsFiltrees.isEmpty() 
                    ? forecasts.stream().limit(horizonHeures).toList() 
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
            log.info("MS3 : probabilité pluie {}h pour villeId={} : {}% (sur {} prévisions horaires)", 
                    horizonHeures, villeId, result, aTraiter.size());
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
