package tn.esprit.irrigation.util;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class SecurityUtil {

    /**
     * Récupère l'userId depuis le JWT Keycloak (claim 'sub')
     */
    public String getCurrentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        
        if (authentication instanceof JwtAuthenticationToken jwtToken) {
            return jwtToken.getToken().getSubject();
        }
        
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentification requise");
    }

    /**
     * Vérifie si l'utilisateur a le rôle ADMIN
     */
    public boolean isAdmin() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        
        if (authentication == null || authentication.getAuthorities() == null) {
            return false;
        }
        
        return authentication.getAuthorities().stream()
            .map(GrantedAuthority::getAuthority)
            .anyMatch(role -> "ROLE_ADMIN".equals(role));
    }

    /**
     * Vérifie que l'utilisateur a le rôle ADMIN, sinon lance une exception 403
     */
    public void requireAdmin() {
        if (!isAdmin()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Accès réservé aux administrateurs");
        }
    }

    /**
     * Récupère le nom d'affichage de l'utilisateur depuis le JWT.
     * Essaie dans l'ordre : name, given_name + family_name, preferred_username, puis null.
     * Ne journalise jamais le token.
     */
    public String nomAffichage() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        
        if (!(authentication instanceof JwtAuthenticationToken jwtToken)) {
            return null;
        }
        
        // 1. Essayer claim "name"
        String name = jwtToken.getToken().getClaimAsString("name");
        if (name != null && !name.isBlank()) {
            return name.trim();
        }
        
        // 2. Essayer given_name + family_name
        String givenName = jwtToken.getToken().getClaimAsString("given_name");
        String familyName = jwtToken.getToken().getClaimAsString("family_name");
        if ((givenName != null && !givenName.isBlank()) || (familyName != null && !familyName.isBlank())) {
            String combined = ((givenName != null ? givenName : "") + " " + (familyName != null ? familyName : "")).trim();
            if (!combined.isEmpty()) {
                return combined;
            }
        }
        
        // 3. Essayer preferred_username
        String preferredUsername = jwtToken.getToken().getClaimAsString("preferred_username");
        if (preferredUsername != null && !preferredUsername.isBlank()) {
            return preferredUsername.trim();
        }
        
        // 4. Aucun nom trouvé
        return null;
    }
}
