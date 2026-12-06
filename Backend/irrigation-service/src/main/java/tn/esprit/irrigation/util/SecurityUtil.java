package tn.esprit.irrigation.util;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.server.ResponseStatusException;

@Component
public class SecurityUtil {

    /**
     * Récupère l'userId depuis l'en-tête X-User-Id
     * TODO: Remplacer par extraction depuis JWT Keycloak
     */
    public String getCurrentUserId() {
        HttpServletRequest request = getCurrentRequest();
        String userId = request.getHeader("X-User-Id");
        return userId != null && !userId.isBlank() ? userId : "demo-user";
    }

    /**
     * Vérifie que l'utilisateur a le rôle ADMIN
     * TODO: Remplacer par vérification des rôles Keycloak depuis JWT
     */
    public void requireAdmin() {
        HttpServletRequest request = getCurrentRequest();
        String role = request.getHeader("X-User-Role");
        
        if (!"ADMIN".equals(role)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Accès réservé aux administrateurs");
        }
    }

    private HttpServletRequest getCurrentRequest() {
        ServletRequestAttributes attributes = 
            (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        
        if (attributes == null) {
            throw new IllegalStateException("Pas de requête HTTP dans le contexte");
        }
        
        return attributes.getRequest();
    }
}
