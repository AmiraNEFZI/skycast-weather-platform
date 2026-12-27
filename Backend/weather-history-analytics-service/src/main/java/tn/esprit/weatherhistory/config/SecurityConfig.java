package tn.esprit.weatherhistory.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Locale;
import java.util.Map;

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

    @Value("${skycast.security.enabled:true}")
    private boolean securityEnabled;

    @Bean
    @ConditionalOnProperty(name = "skycast.security.enabled", havingValue = "true", matchIfMissing = true)
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(AbstractHttpConfigurer::disable)
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                // Actuator public
                .requestMatchers("/actuator/health", "/actuator/info").permitAll()
                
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
                .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter()))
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

    /**
     * Convertisseur JWT aligné sur les autres MS : realm_access.roles (user/admin)
     * -> ROLE_USER / ROLE_ADMIN.
     */
    private JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            Collection<GrantedAuthority> authorities = new ArrayList<>();
            Object realmAccess = jwt.getClaim("realm_access");
            if (realmAccess instanceof Map<?, ?> realm) {
                Object roles = realm.get("roles");
                if (roles instanceof Collection<?> roleList) {
                    for (Object role : roleList) {
                        if (role != null) {
                            authorities.add(new SimpleGrantedAuthority(
                                    "ROLE_" + role.toString().toUpperCase(Locale.ROOT)));
                        }
                    }
                }
            }
            return authorities;
        });
        return converter;
    }
}
