package tn.esprit.weatherhistory.config;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;

class KeycloakJwtConverterTest {

    @Test
    void extraitLesRolesRealmEtClientAvecPrefixeRole() {
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "none")
                .subject("admin1")
                .claim("realm_access", Map.of("roles", List.of("user", "admin")))
                .claim("resource_access", Map.of(
                        "skycast-postman", Map.of("roles", List.of("offline_access"))))
                .build();

        JwtAuthenticationToken authentication =
                (JwtAuthenticationToken) KeycloakJwtConverter.build().convert(jwt);

        var authorities = authentication.getAuthorities().stream()
                .map(authority -> authority.getAuthority())
                .toList();
        assertTrue(authorities.contains("ROLE_USER"));
        assertTrue(authorities.contains("ROLE_ADMIN"));
        assertTrue(authorities.contains("ROLE_OFFLINE_ACCESS"));
    }
}
