package tn.esprit.notificationalert.forecast;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.loadbalancer.LoadBalancerClient;
import org.springframework.context.annotation.Profile;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;
import tn.esprit.notificationalert.event.PrevisionsActualiseesEvent;

import java.net.URI;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;

@Component
@Profile("forecast-rest")
public class RestForecastSnapshotProvider implements ForecastSnapshotProvider {

    private static final String SERVICE = "forecast-service";

    private final RestClient client;
    private final LoadBalancerClient loadBalancer;
    private final ZoneId fuseau;

    public RestForecastSnapshotProvider(
            @Qualifier("forecastRestClient")
            RestClient client,
            LoadBalancerClient loadBalancer,
            @Value("${app.forecast.rest.zone}")
            String zone) {

        this.client = client;
        this.loadBalancer = loadBalancer;
        this.fuseau = ZoneId.of(zone);
    }

    @Override
    public ForecastSnapshot charger(
            PrevisionsActualiseesEvent event) {

        verifierEvenement(event);

        long villeId = Long.parseLong(event.villeId());

        Instant actualiseLe = event.synchroniseLe();
        // MS3 horodate modifieLe en UTC ; le fuseau configure sert aux heures
        // locales des previsions (ville tunisienne : Africa/Tunis).
        LocalDateTime synchroniseLeUtc =
                LocalDateTime.ofInstant(actualiseLe, ZoneOffset.UTC);

        String identifiant =
                "previsions:" + villeId + ":" + actualiseLe;

        if (event.nombrePrevisionsHoraires() == 0) {
            return new ForecastSnapshot(
                    identifiant,
                    villeId,
                    event.cityName(),
                    actualiseLe,
                    fuseau,
                    List.of());
        }

        ServiceInstance instance;

        try {
            instance = loadBalancer.choose(SERVICE);
        } catch (RuntimeException exception) {
            throw new ForecastAccessException(
                    "Impossible de découvrir forecast-service.",
                    exception);
        }

        if (instance == null) {
            throw new ForecastAccessException(
                    "Aucune instance disponible pour forecast-service.");
        }

        URI uri = UriComponentsBuilder
                .fromUri(instance.getUri())
                .replacePath("/api/forecasts/horaires/{villeId}")
                .replaceQuery(null)
                .fragment(null)
                .buildAndExpand(villeId)
                .encode()
                .toUri();

        List<PrevisionHoraire> heures;

        try {
            heures = client.get()
                    .uri(uri)
                    .accept(MediaType.APPLICATION_JSON)
                    .retrieve()
                    .body(
                            new ParameterizedTypeReference<
                                    List<PrevisionHoraire>>() {});

        } catch (RestClientResponseException exception) {
            throw new ForecastAccessException(
                    "Forecast a répondu HTTP "
                            + exception.getStatusCode().value(),
                    exception);

        } catch (RestClientException exception) {
            throw new ForecastAccessException(
                    "Forecast indisponible ou réponse illisible.",
                    exception);
        }

        if (heures == null) {
            throw new ForecastAccessException(
                    "Réponse Forecast sans corps JSON.");
        }

        for (PrevisionHoraire heure : heures) {
            if (heure == null
                    || !event.villeId().equals(heure.villeId())
                    || heure.dateHeure() == null) {

                throw new ForecastAccessException(
                        "Réponse Forecast invalide ou mauvaise ville.");
            }

            if (heure.probabilitePluie() != null
                    && (heure.probabilitePluie() < 0
                    || heure.probabilitePluie() > 100)) {

                throw new ForecastAccessException(
                        "Probabilité de pluie invalide.");
            }

            if (heure.modifieLe() != null
                    && heure.modifieLe()
                    .isAfter(synchroniseLeUtc)) {

                throw new ForecastAccessException(
                        "Prévisions plus récentes que l'événement reçu : "
                                + "une nouvelle mise à jour doit être traitée.");
            }
        }

        return new ForecastSnapshot(
                identifiant,
                villeId,
                event.cityName(),
                actualiseLe,
                fuseau,
                heures);
    }

    private void verifierEvenement(
            PrevisionsActualiseesEvent event) {

        if (event == null
                || event.villeId() == null
                || !event.villeId().matches("[1-9][0-9]*")
                || event.synchroniseLe() == null
                || event.nombrePrevisionsHoraires() == null
                || event.nombrePrevisionsHoraires() < 0
                || event.nombrePrevisionsQuotidiennes() == null
                || event.nombrePrevisionsQuotidiennes() < 0) {

            throw new IllegalArgumentException(
                    "Événement de prévisions invalide.");
        }
    }
}
