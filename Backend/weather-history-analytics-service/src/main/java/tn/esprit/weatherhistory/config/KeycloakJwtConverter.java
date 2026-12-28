package tn.esprit.weatherhistory.config;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Maps Keycloak realm and client roles to Spring Security authorities
 * ({@code user} -> {@code ROLE_USER}, {@code admin} -> {@code ROLE_ADMIN}).
 */
public final class KeycloakJwtConverter {

    private KeycloakJwtConverter() {
    }

    public static JwtAuthenticationConverter build() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(new RolesConverter());
        return converter;
    }

    static final class RolesConverter implements Converter<Jwt, Collection<GrantedAuthority>> {

        @Override
        public Collection<GrantedAuthority> convert(Jwt jwt) {
            Set<String> roles = new LinkedHashSet<>();
            Object realm = jwt.getClaim("realm_access");
            if (realm instanceof Map<?, ?> realmClaims) {
                addRoles(roles, realmClaims.get("roles"));
            }
            Object resources = jwt.getClaim("resource_access");
            if (resources instanceof Map<?, ?> allClients) {
                for (Object client : allClients.values()) {
                    if (client instanceof Map<?, ?> clientClaims) {
                        addRoles(roles, clientClaims.get("roles"));
                    }
                }
            }
            List<GrantedAuthority> authorities = new ArrayList<>();
            for (String role : roles) {
                authorities.add(new SimpleGrantedAuthority("ROLE_" + role.toUpperCase(Locale.ROOT)));
            }
            return authorities;
        }

        private static void addRoles(Set<String> target, Object value) {
            if (value instanceof Collection<?> roles) {
                for (Object role : roles) {
                    if (role != null) {
                        target.add(String.valueOf(role));
                    }
                }
            }
        }
    }
}
