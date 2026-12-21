package tn.esprit.irrigation.config;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;

import java.util.*;

public final class KeycloakJwtConverter {

    private KeycloakJwtConverter() {}

    public static JwtAuthenticationConverter build() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        // Remplacer complètement l'extracteur par défaut pour éviter les SCOPE_*
        converter.setJwtGrantedAuthoritiesConverter(new RolesConverter());
        return converter;
    }

    static final class RolesConverter implements Converter<Jwt, Collection<GrantedAuthority>> {
        @Override
        public Collection<GrantedAuthority> convert(Jwt jwt) {
            Set<String> roles = new LinkedHashSet<>();
            Object realm = jwt.getClaim("realm_access");
            if (realm instanceof Map<?, ?> m) addRoles(roles, m.get("roles"));
            Object resources = jwt.getClaim("resource_access");
            if (resources instanceof Map<?, ?> all) {
                for (Object client : all.values()) {
                    if (client instanceof Map<?, ?> c) addRoles(roles, c.get("roles"));
                }
            }
            List<GrantedAuthority> authorities = new ArrayList<>();
            for (String role : roles) {
                authorities.add(new SimpleGrantedAuthority("ROLE_" + role.toUpperCase(Locale.ROOT)));
            }
            return authorities;
        }

        private static void addRoles(Set<String> target, Object value) {
            if (value instanceof Collection<?> c) {
                for (Object r : c) {
                    if (r != null) target.add(String.valueOf(r));
                }
            }
        }
    }
}
