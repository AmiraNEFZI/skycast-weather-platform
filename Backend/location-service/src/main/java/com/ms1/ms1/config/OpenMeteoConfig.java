package com.ms1.ms1.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Duration;

@Configuration
public class OpenMeteoConfig {

    /**
     * Built directly rather than injecting RestClient.Builder: in Spring Boot 4 the builder bean
     * is only auto-configured when the restclient starter is on the classpath.
     */
    @Bean
    public RestClient openMeteoRestClient(
            @Value("${openmeteo.geocoding.base-url}") String baseUrl,
            @Value("${openmeteo.geocoding.connect-timeout}") Duration connectTimeout,
            @Value("${openmeteo.geocoding.read-timeout}") Duration readTimeout) {

        var requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(connectTimeout);
        requestFactory.setReadTimeout(readTimeout);

        return RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .build();
    }
}
