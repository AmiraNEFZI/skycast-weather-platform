package com.skycast.gateway.config;

import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class StaticRoutesConfig {

    @Bean
    public RouteLocator gatewayRoutes(RouteLocatorBuilder builder) {
        return builder.routes()
                .route("forecast-static", r -> r
                        .path("/api/forecasts/**")
                        .uri("http://localhost:8083"))
                .route("forecast-activities-static", r -> r
                        .path("/api/activities/**")
                        .uri("http://localhost:8083"))
                .route("forecast-admin-static", r -> r
                        .path("/api/admin/**")
                        .uri("http://localhost:8083"))
                .build();
    }

}
