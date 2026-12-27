package tn.esprit.notificationalert.Config;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;

import java.util.Collection;
import java.util.HashSet;
import java.util.Map;

public class KeycloakJwtAuthenticationConverter
        implements Converter<Jwt, AbstractAuthenticationToken> {

    private final JwtGrantedAuthoritiesConverter scopeConverter =
            new JwtGrantedAuthoritiesConverter();

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        Collection<GrantedAuthority> authorities =
                new HashSet<>(scopeConverter.convert(jwt));

        Map<String, Object> realmAccess = jwt.getClaim("realm_access");

        if (realmAccess != null
                && realmAccess.get("roles") instanceof Collection<?> roles) {

            for (Object role : roles) {
                if ("user".equals(role)) {
                    authorities.add(new SimpleGrantedAuthority("ROLE_USER"));
                } else if ("admin".equals(role)) {
                    authorities.add(new SimpleGrantedAuthority("ROLE_ADMIN"));
                }
            }
        }

        return new JwtAuthenticationToken(
                jwt, authorities, jwt.getSubject());
    }
}