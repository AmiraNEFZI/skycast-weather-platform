package tn.esprit.airqualityuvservice.config;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Locale;

public class JwtRoleConverter
        implements Converter<Jwt, Collection<GrantedAuthority>> {

    @Override
    public Collection<GrantedAuthority> convert(Jwt jwt) {

        List<GrantedAuthority> authorities = new ArrayList<>();

        Map<String, Object> realmAccess =
                jwt.getClaimAsMap("realm_access");

        if (realmAccess != null
                && realmAccess.get("roles") instanceof Collection<?> roles) {

            for (Object role : roles) {
                if (role instanceof String roleName) {

                    authorities.add(
                            new SimpleGrantedAuthority(
                                    "ROLE_" + roleName.toUpperCase(Locale.ROOT)
                            )
                    );
                }
            }
        }

        return authorities;
    }
}