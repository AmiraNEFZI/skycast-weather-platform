package com.example.Getway;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsConfigurationSource;
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    @Bean
    @ConditionalOnProperty(
            name = "skycast.security.enabled",
            havingValue = "true",
            matchIfMissing = true
    )
    public SecurityWebFilterChain securedChain(ServerHttpSecurity http) {
        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .cors(Customizer.withDefaults())
                .authorizeExchange(exchange -> exchange
                        // Requetes CORS
                        .pathMatchers(HttpMethod.OPTIONS, "/**")
                        .permitAll()
                        // Eureka et monitoring
                        .pathMatchers(
                                "/eureka/**",
                                "/actuator/health/**"
                        ).permitAll()
                        // Irrigation - Consultation publique
                        .pathMatchers(
                                HttpMethod.GET,
                                "/api/irrigation/cultures",
                                "/api/irrigation/cultures/**"
                        ).permitAll()
                        // MS6 - Air Quality et UV
                        // Consultation publique
                        .pathMatchers(
                                HttpMethod.GET,
                                "/api/air-quality/current/**",
                                "/api/air-quality/history/**",
                                "/api/air-quality/average/**"
                        ).permitAll()
                        .pathMatchers(HttpMethod.GET, "/cities/**", "/locations/**", "/api/locations/**").permitAll()
                        // Autres requetes : authentification obligatoire
                        .anyExchange().authenticated()
                )
                .oauth2ResourceServer(oauth ->
                        oauth.jwt(Customizer.withDefaults())
                )
                .build();
    }

    // Mode de developpement sans Keycloak
    @Bean
    @ConditionalOnProperty(
            name = "skycast.security.enabled",
            havingValue = "false"
    )
    public SecurityWebFilterChain openChain(ServerHttpSecurity http) {
        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .cors(Customizer.withDefaults())
                .authorizeExchange(exchange ->
                        exchange.anyExchange().permitAll()
                )
                .build();
    }

    // Autoriser les requetes provenant du frontend Angular
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(
                List.of("http://localhost:4200")
        );
        config.setAllowedMethods(
                List.of("GET", "POST", "PUT", "DELETE", "OPTIONS")
        );
        config.setAllowedHeaders(List.of("*"));
        config.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource source =
                new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}