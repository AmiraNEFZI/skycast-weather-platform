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
    @ConditionalOnProperty(name = "skycast.security.enabled", havingValue = "true", matchIfMissing = true)
    public SecurityWebFilterChain securedChain(ServerHttpSecurity http) {
        return http.csrf(ServerHttpSecurity.CsrfSpec::disable)
                .cors(Customizer.withDefaults())
                .authorizeExchange(exchange -> exchange
                        .pathMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .pathMatchers("/eureka/**", "/actuator/health/**").permitAll()
                        // OpenAPI docs
                        .pathMatchers(HttpMethod.GET, "/forecast-service/v3/api-docs", "/notifications/v3/api-docs", "/air-quality/v3/api-docs").permitAll()
                        // Public reads - no token needed
                        .pathMatchers(HttpMethod.GET, "/api/forecasts/horaires/**").permitAll()
                        .pathMatchers(HttpMethod.GET, "/api/forecasts/quotidiennes/**").permitAll()
                        .pathMatchers(HttpMethod.GET, "/api/forecasts/actuelle/**").permitAll()
                        .pathMatchers(HttpMethod.GET, "/api/irrigation/cultures", "/api/irrigation/cultures/**").permitAll()
                        // MS6 : consultation publique air et UV ; les ecritures restent protegees (ADMIN cote MS6)
                        .pathMatchers(HttpMethod.GET,
                                "/api/air-quality/current/**",
                                "/api/air-quality/history/**",
                                "/api/air-quality/average/**").permitAll()
                        // MS1 : lecture publique des villes, sauf les restrictions (token obligatoire)
                        .pathMatchers(HttpMethod.GET, "/cities/*/restrictions").authenticated()
                        // MS1 public catalogue reads (admin routes still require a valid Bearer token;
                        // MS1 itself enforces ROLE_ADMIN on /admin/**)
                        .pathMatchers(HttpMethod.GET,
                                "/cities", "/cities/**",
                                "/locations/**",
                                "/api/locations/**").permitAll()
                        .anyExchange().authenticated())
                .oauth2ResourceServer(oauth -> oauth.jwt(Customizer.withDefaults()))
                .build();
    }

    @Bean
    @ConditionalOnProperty(name = "skycast.security.enabled", havingValue = "false")
    public SecurityWebFilterChain openChain(ServerHttpSecurity http) {
        return http.csrf(ServerHttpSecurity.CsrfSpec::disable)
                .cors(Customizer.withDefaults())
                .authorizeExchange(exchange -> exchange.anyExchange().permitAll())
                .build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(List.of("http://localhost:4200"));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
