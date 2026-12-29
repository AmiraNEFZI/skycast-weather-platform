package tn.esprit.irrigation.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;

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
                // Documentation Swagger / OpenAPI
                .requestMatchers(HttpMethod.GET,
                        "/swagger-ui.html", "/swagger-ui/**",
                        "/v3/api-docs", "/v3/api-docs/**", "/v3/api-docs.yaml").permitAll()
                .requestMatchers("/api/irrigation/instance").permitAll()
                // Visiteur : lecture du catalogue de cultures
                .requestMatchers(HttpMethod.GET, "/api/irrigation/cultures", "/api/irrigation/cultures/**").permitAll()
                // Admin : cultures (écriture), restrictions (gestion), administration
                .requestMatchers(HttpMethod.POST, "/api/irrigation/cultures", "/api/irrigation/cultures/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.PUT, "/api/irrigation/cultures/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.DELETE, "/api/irrigation/cultures/**").hasRole("ADMIN")
                .requestMatchers("/api/irrigation/admin/**").hasRole("ADMIN")
                // Restrictions actives d'une ville : tout utilisateur connecté
                .requestMatchers(HttpMethod.GET, "/api/irrigation/restrictions/actives").hasAnyRole("USER", "ADMIN")
                .requestMatchers("/api/irrigation/restrictions", "/api/irrigation/restrictions/**").hasRole("ADMIN")
                // Parcelles, bilans, irrigations, décision : utilisateur connecté
                .anyRequest().hasAnyRole("USER", "ADMIN")
            )
            .oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt -> jwt.jwtAuthenticationConverter(KeycloakJwtConverter.build())));
        return http.build();
    }
}
