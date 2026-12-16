package tn.esprit.irrigation.config;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Test unitaire pour KeycloakJwtConverter (sans Spring Context ni Keycloak)
 * Vérifie l'extraction des rôles depuis realm_access et resource_access
 */
class KeycloakJwtConverterTest {

    @Test
    void testConversionAvecRolesRealmEtClient() {
        // Given : JWT avec rôles de realm ET de client
        Jwt jwt = Jwt.withTokenValue("test-token")
            .header("alg", "none")
            .claim("sub", "user1")
            .claim("realm_access", Map.of("roles", List.of("user", "admin")))
            .claim("resource_access", Map.of(
                "irrigation-service", Map.of("roles", List.of("admin"))
            ))
            .issuedAt(Instant.now())
            .expiresAt(Instant.now().plusSeconds(3600))
            .build();

        // When
        JwtAuthenticationConverter converter = KeycloakJwtConverter.build();
        Collection<GrantedAuthority> authorities = converter.convert(jwt).getAuthorities();

        // Then : Doit avoir 2 rôles uniques (ROLE_USER et ROLE_ADMIN), pas de doublon
        assertNotNull(authorities);
        assertTrue(authorities.size() >= 2, "Doit avoir au moins ROLE_USER et ROLE_ADMIN");
        
        List<String> roles = authorities.stream()
            .map(GrantedAuthority::getAuthority)
            .filter(role -> role.startsWith("ROLE_"))
            .distinct()
            .sorted()
            .toList();
        
        assertTrue(roles.contains("ROLE_ADMIN"), "Doit contenir ROLE_ADMIN");
        assertTrue(roles.contains("ROLE_USER"), "Doit contenir ROLE_USER");
    }

    @Test
    void testConversionAvecSeulementRolesRealm() {
        // Given : JWT avec seulement des rôles de realm
        Jwt jwt = Jwt.withTokenValue("test-token")
            .header("alg", "none")
            .claim("sub", "user2")
            .claim("realm_access", Map.of("roles", List.of("user")))
            .issuedAt(Instant.now())
            .expiresAt(Instant.now().plusSeconds(3600))
            .build();

        // When
        JwtAuthenticationConverter converter = KeycloakJwtConverter.build();
        Collection<GrantedAuthority> authorities = converter.convert(jwt).getAuthorities();

        // Then
        assertNotNull(authorities);
        List<String> roles = authorities.stream()
            .map(GrantedAuthority::getAuthority)
            .filter(role -> role.startsWith("ROLE_"))
            .toList();
        
        assertTrue(roles.contains("ROLE_USER"), "Doit contenir ROLE_USER");
    }

    @Test
    void testConversionAvecSeulementRolesClient() {
        // Given : JWT avec seulement des rôles de client
        Jwt jwt = Jwt.withTokenValue("test-token")
            .header("alg", "none")
            .claim("sub", "user3")
            .claim("resource_access", Map.of(
                "irrigation-service", Map.of("roles", List.of("admin", "user"))
            ))
            .issuedAt(Instant.now())
            .expiresAt(Instant.now().plusSeconds(3600))
            .build();

        // When
        JwtAuthenticationConverter converter = KeycloakJwtConverter.build();
        Collection<GrantedAuthority> authorities = converter.convert(jwt).getAuthorities();

        // Then
        assertNotNull(authorities);
        List<String> roles = authorities.stream()
            .map(GrantedAuthority::getAuthority)
            .filter(role -> role.startsWith("ROLE_"))
            .distinct()
            .sorted()
            .toList();
        
        assertTrue(roles.contains("ROLE_ADMIN"), "Doit contenir ROLE_ADMIN");
        assertTrue(roles.contains("ROLE_USER"), "Doit contenir ROLE_USER");
    }

    @Test
    void testConversionSansRoles() {
        // Given : JWT sans rôles
        Jwt jwt = Jwt.withTokenValue("test-token")
            .header("alg", "none")
            .claim("sub", "user4")
            .issuedAt(Instant.now())
            .expiresAt(Instant.now().plusSeconds(3600))
            .build();

        // When
        JwtAuthenticationConverter converter = KeycloakJwtConverter.build();
        Collection<GrantedAuthority> authorities = converter.convert(jwt).getAuthorities();

        // Then : Peut contenir des autorités par défaut (SCOPE_*), on vérifie juste qu'il n'y a pas de ROLE_*
        assertNotNull(authorities);
        List<String> roleAuthorities = authorities.stream()
            .map(GrantedAuthority::getAuthority)
            .filter(role -> role.startsWith("ROLE_"))
            .toList();
        
        assertTrue(roleAuthorities.isEmpty(), "JWT sans rôles ne doit pas avoir de ROLE_*");
    }

    @Test
    void testConversionEviteDoublons() {
        // Given : JWT avec même rôle dans realm ET client
        Jwt jwt = Jwt.withTokenValue("test-token")
            .header("alg", "none")
            .claim("sub", "user5")
            .claim("realm_access", Map.of("roles", List.of("admin", "user")))
            .claim("resource_access", Map.of(
                "irrigation-service", Map.of("roles", List.of("admin")),
                "other-service", Map.of("roles", List.of("user"))
            ))
            .issuedAt(Instant.now())
            .expiresAt(Instant.now().plusSeconds(3600))
            .build();

        // When
        JwtAuthenticationConverter converter = KeycloakJwtConverter.build();
        Collection<GrantedAuthority> authorities = converter.convert(jwt).getAuthorities();

        // Then : Ne doit pas avoir de doublons
        assertNotNull(authorities);
        List<String> roles = authorities.stream()
            .map(GrantedAuthority::getAuthority)
            .filter(role -> role.startsWith("ROLE_"))
            .distinct()
            .sorted()
            .toList();
        
        // Vérifier qu'on a bien les 2 rôles
        assertTrue(roles.contains("ROLE_ADMIN"), "Doit contenir ROLE_ADMIN");
        assertTrue(roles.contains("ROLE_USER"), "Doit contenir ROLE_USER");
        
        // Vérifier qu'il n'y a pas plus de 2 rôles (pas de doublons)
        long adminCount = authorities.stream()
            .map(GrantedAuthority::getAuthority)
            .filter(role -> "ROLE_ADMIN".equals(role))
            .count();
        long userCount = authorities.stream()
            .map(GrantedAuthority::getAuthority)
            .filter(role -> "ROLE_USER".equals(role))
            .count();
        
        assertEquals(1, adminCount, "ROLE_ADMIN ne doit apparaître qu'une seule fois");
        assertEquals(1, userCount, "ROLE_USER ne doit apparaître qu'une seule fois");
    }
}
