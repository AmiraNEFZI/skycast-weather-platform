package tn.esprit.irrigation.service;

import feign.FeignException;
import feign.RetryableException;
import feign.codec.DecodeException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.irrigation.client.LocationClient;
import tn.esprit.irrigation.client.dto.VilleDto;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Service de résolution et vérification des villes via MS1 (service location).
 * Cache les résultats en mémoire (1h) pour éviter les appels répétés.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class VilleService {

    private final LocationClient locationClient;

    @Value("${ms1.verification.enabled:false}")
    private boolean verificationEnabled;

    // Cache : villeId → (VilleInfo, timestamp expiration)
    private final Map<String, CacheEntry> cache = new ConcurrentHashMap<>();
    private static final long CACHE_DURATION_MS = 3600_000; // 1 heure

    /**
     * Résout les informations d'une ville.
     * 
     * @param villeId Identifiant de la ville (doit être numérique si vérification activée)
     * @param villeNomFourni Nom fourni par l'utilisateur (utilisé si vérification désactivée)
     * @return VilleInfo avec nom et coordonnées
     * @throws ResponseStatusException 400 si villeId invalide, 404 si ville introuvable, 
     *         503 si MS1 indisponible, 502 si réponse invalide
     */
    public VilleInfo resoudre(String villeId, String villeNomFourni) {
        if (!verificationEnabled) {
            // Pas de vérification : utiliser le nom fourni (nettoyé)
            String nomNettoye = villeNomFourni != null ? villeNomFourni.trim() : null;
            if (nomNettoye != null && nomNettoye.isEmpty()) {
                nomNettoye = null;
            }

            if (nomNettoye == null) {
                return resoudreAuMieux(villeId);
            }

            log.debug("Vérification MS1 désactivée : villeId={}, nom={}", villeId, nomNettoye);
            return new VilleInfo(villeId, nomNettoye, null, null);
        }

        // Vérification activée : villeId doit être un entier positif
        Long cityId;
        try {
            cityId = Long.parseLong(villeId);
            if (cityId <= 0) {
                throw new NumberFormatException();
            }
        } catch (NumberFormatException e) {
            log.warn("villeId invalide : '{}' (doit être un entier positif)", villeId);
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, 
                    "villeId invalide : identifiant numérique de ville attendu");
        }

        // Vérifier le cache
        CacheEntry cached = cache.get(villeId);
        if (cached != null && System.currentTimeMillis() < cached.expiration) {
            log.debug("Cache hit pour villeId={}", villeId);
            return cached.villeInfo;
        }

        // Appeler MS1
        try {
            VilleDto dto = locationClient.getById(cityId);
            
            if (dto == null || dto.name() == null) {
                log.warn("MS1 : réponse vide pour cityId={}", cityId);
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, 
                        "Réponse invalide du service de localisation");
            }

            Double lat = dto.latitude() != null ? dto.latitude().doubleValue() : null;
            Double lon = dto.longitude() != null ? dto.longitude().doubleValue() : null;
            
            VilleInfo info = new VilleInfo(villeId, dto.name(), lat, lon);
            
            // Mettre en cache (ne jamais cacher les erreurs)
            cache.put(villeId, new CacheEntry(info, System.currentTimeMillis() + CACHE_DURATION_MS));
            
            log.info("MS1 : ville {} résolue : nom='{}', lat={}, lon={}", 
                    villeId, dto.name(), lat, lon);
            return info;

        } catch (FeignException.NotFound e) {
            log.warn("MS1 : ville {} introuvable (404)", villeId);
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, 
                    "Ville introuvable dans le service de localisation");
        } catch (FeignException.ServiceUnavailable | RetryableException e) {
            log.error("MS1 : service indisponible pour cityId={} : {}", cityId, e.getMessage());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, 
                    "Service de localisation indisponible");
        } catch (DecodeException e) {
            log.error("MS1 : réponse JSON invalide pour cityId={} : {}", cityId, e.getMessage());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, 
                    "Réponse invalide du service de localisation");
        } catch (FeignException e) {
            if (e.getMessage() != null && e.getMessage().contains("Load balancer does not have available server")) {
                log.error("MS1 : aucune instance disponible dans Eureka");
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, 
                        "Service de localisation indisponible");
            }
            log.error("MS1 : erreur Feign pour cityId={} : {}", cityId, e.getMessage());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, 
                    "Réponse invalide du service de localisation");
        } catch (ResponseStatusException e) {
            // Propager les exceptions métier
            throw e;
        } catch (Exception e) {
            log.error("MS1 : erreur inattendue pour cityId={} : {}", cityId, e.getMessage(), e);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, 
                    "Réponse invalide du service de localisation");
        }
    }

    private VilleInfo resoudreAuMieux(String villeId) {
        Long cityId;
        try {
            cityId = Long.parseLong(villeId);
            if (cityId <= 0) {
                return new VilleInfo(villeId, null, null, null);
            }
        } catch (NumberFormatException | NullPointerException e) {
            return new VilleInfo(villeId, null, null, null);
        }

        CacheEntry cached = cache.get(villeId);
        if (cached != null && System.currentTimeMillis() < cached.expiration) {
            return cached.villeInfo;
        }

        try {
            VilleDto dto = locationClient.getById(cityId);
            if (dto == null || dto.name() == null) {
                log.warn("Résolution MS1 indisponible pour villeId={}", villeId);
                return new VilleInfo(villeId, null, null, null);
            }

            Double lat = dto.latitude() != null ? dto.latitude().doubleValue() : null;
            Double lon = dto.longitude() != null ? dto.longitude().doubleValue() : null;
            VilleInfo info = new VilleInfo(villeId, dto.name(), lat, lon);
            cache.put(villeId, new CacheEntry(info, System.currentTimeMillis() + CACHE_DURATION_MS));
            return info;
        } catch (Exception e) {
            log.warn("Résolution MS1 indisponible pour villeId={}", villeId);
            return new VilleInfo(villeId, null, null, null);
        }
    }

    /**
     * Entrée de cache avec timestamp d'expiration.
     */
    private record CacheEntry(VilleInfo villeInfo, long expiration) {}
}
