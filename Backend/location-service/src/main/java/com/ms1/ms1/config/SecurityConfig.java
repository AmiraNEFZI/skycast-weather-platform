package com.ms1.ms1.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;

/**
 * MS1 resource server for the SkyCast Keycloak realm.
 *
 * <p>Public catalogue/geocoding reads stay open (visitors and internal microservices such as
 * MS4's {@code GET /api/locations/cities/{id}}). All {@code /admin/**} operations require the
 * {@code admin} realm role; authenticated users need {@code user} or {@code admin}.</p>
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/actuator/health/**", "/actuator/info").permitAll()
                // MS2-backed enrichment needs a USER/ADMIN token (MS2 requires it; MS1 forwards it).
                // Declared before the public GET /cities/** rule below.
                .requestMatchers(HttpMethod.GET, "/cities/*/restrictions").hasAnyRole("USER", "ADMIN")
                // Asynchronous MS2 -> MS1 restriction read model: same audience as restrictions.
                // Declared before the public GET /cities/** and /locations/** rules below.
                .requestMatchers(HttpMethod.GET,
                    "/cities/*/irrigation-restrictions", "/locations/restrictions")
                    .hasAnyRole("USER", "ADMIN")
                // Public reads: city catalogue, near-by search, geocoding and lookup aliases
                .requestMatchers(HttpMethod.GET,
                    "/cities", "/cities/**",
                    "/locations/**",
                    "/api/locations/**").permitAll()
                // Admin catalogue management (cities, countries, timezones)
                .requestMatchers("/admin/**").hasRole("ADMIN")
                .anyRequest().hasAnyRole("USER", "ADMIN")
            )
            .oauth2ResourceServer(oauth2 -> oauth2.jwt(
                jwt -> jwt.jwtAuthenticationConverter(KeycloakJwtConverter.build())));
        return http.build();
    }
}
