package tn.esprit.notificationalert.Config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;

@Configuration
@Profile("forecast-rest")
public class ForecastRestClientConfig {

    @Bean
    public RestClient forecastRestClient(
            @Value("${app.forecast.rest.connect-timeout-ms:3000}")
            int connectMs,
            @Value("${app.forecast.rest.read-timeout-ms:5000}")
            int readMs) {

        if (connectMs <= 0 || readMs <= 0) {
            throw new IllegalArgumentException(
                    "Délais HTTP invalides.");
        }

        HttpClient http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(connectMs))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();

        JdkClientHttpRequestFactory factory =
                new JdkClientHttpRequestFactory(http);

        factory.setReadTimeout(Duration.ofMillis(readMs));

        return RestClient.builder()
                .requestFactory(factory)
                .build();
    }
}