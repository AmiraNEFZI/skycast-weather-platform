package com.skycast.favoritespreferences.security;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.Collection;
import java.util.stream.Collectors;

public class JwtAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {
    
    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        Collection<GrantedAuthority> authorities = extractAuthorities(jwt);
        return new UsernamePasswordAuthenticationToken(jwt, "N/A", authorities);
    }
    
    private Collection<GrantedAuthority> extractAuthorities(Jwt jwt) {
        // Extract roles from the 'roles' claim or 'realm_access.roles'
        Collection<String> roles = jwt.getClaimAsStringList("roles");
        
        if (roles == null) {
            // Try to get roles from realm_access claim (Keycloak structure)
            var realmAccess = jwt.getClaimAsMap("realm_access");
            if (realmAccess != null) {
                roles = (Collection<String>) realmAccess.get("roles");
            }
        }
        
        if (roles == null) {
            roles = java.util.Collections.emptyList();
        }
        
        return roles.stream()
            .map(role -> new SimpleGrantedAuthority("ROLE_" + role.toUpperCase()))
            .collect(Collectors.toList());
    }
}
