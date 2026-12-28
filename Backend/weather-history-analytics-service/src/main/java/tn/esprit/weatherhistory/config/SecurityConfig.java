package tn.esprit.weatherhistory.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Configuration de sécurité OAuth2 Resource Server (Keycloak)
 * GET = utilisateur authentifié
 * POST/PUT/DELETE/import = rôle admin
 * Désactivable via skycast.security.enabled=false
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    @ConditionalOnProperty(name = "skycast.security.enabled", havingValue = "true", matchIfMissing = true)
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(AbstractHttpConfigurer::disable)
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                // Actuator public
                .requestMatchers("/actuator/health", "/actuator/health/**", "/actuator/info").permitAll()

                // GET = utilisateur authentifié
                .requestMatchers(HttpMethod.GET, "/api/history/**").authenticated()

                // POST/PUT/DELETE = admin
                .requestMatchers(HttpMethod.POST, "/api/history/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.PUT, "/api/history/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.DELETE, "/api/history/**").hasRole("ADMIN")

                // Tout le reste nécessite authentification
                .anyRequest().authenticated()
            )
            .oauth2ResourceServer(oauth2 -> oauth2
                .jwt(jwt -> jwt.jwtAuthenticationConverter(KeycloakJwtConverter.build()))
            );

        return http.build();
    }

    @Bean
    @ConditionalOnProperty(name = "skycast.security.enabled", havingValue = "false")
    public SecurityFilterChain noSecurityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(AbstractHttpConfigurer::disable)
            .authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
        return http.build();
    }
}
