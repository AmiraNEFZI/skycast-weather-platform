package com.ms1.ms1.config;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit test for KeycloakJwtConverter (no Spring context, no Keycloak):
 * checks role extraction from realm_access and resource_access.
 */
class KeycloakJwtConverterTest {

    private static Jwt jwt(Map<String, Object> claims) {
        var builder = Jwt.withTokenValue("test-token")
                .header("alg", "none")
                .claim("sub", "user-1")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(3600));
        claims.forEach(builder::claim);
        return builder.build();
    }

    private static List<String> roles(Jwt jwt) {
        JwtAuthenticationConverter converter = KeycloakJwtConverter.build();
        Collection<GrantedAuthority> authorities = converter.convert(jwt).getAuthorities();
        assertThat(authorities).isNotNull();
        return authorities.stream()
                .map(GrantedAuthority::getAuthority)
                .filter(role -> role.startsWith("ROLE_"))
                .toList();
    }

    @Test
    void convertsRealmAndClientRolesWithoutDuplicates() {
        Jwt jwt = jwt(Map.of(
                "realm_access", Map.of("roles", List.of("user", "admin")),
                "resource_access", Map.of(
                        "location-service", Map.of("roles", List.of("admin")),
                        "other-service", Map.of("roles", List.of("user")))));

        List<String> roles = roles(jwt);

        assertThat(roles).containsExactlyInAnyOrder("ROLE_USER", "ROLE_ADMIN");
    }

    @Test
    void convertsRealmRolesOnly() {
        Jwt jwt = jwt(Map.of("realm_access", Map.of("roles", List.of("user"))));

        assertThat(roles(jwt)).containsExactly("ROLE_USER");
    }

    @Test
    void convertsClientRolesOnly() {
        Jwt jwt = jwt(Map.of(
                "resource_access", Map.of(
                        "location-service", Map.of("roles", List.of("admin", "user")))));

        assertThat(roles(jwt)).containsExactlyInAnyOrder("ROLE_USER", "ROLE_ADMIN");
    }

    @Test
    void tokenWithoutRolesHasNoRoleAuthorities() {
        Jwt jwt = jwt(Map.of());

        assertThat(roles(jwt)).isEmpty();
    }
}
