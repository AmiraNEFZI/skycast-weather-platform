package com.skycast.forecastservice.service;

import com.skycast.forecastservice.client.MS1LocationClient;
import com.skycast.forecastservice.client.dto.VilleDto;
import com.skycast.forecastservice.exception.BadGatewayException;
import com.skycast.forecastservice.exception.ConflictException;
import com.skycast.forecastservice.exception.ResourceNotFoundException;
import com.skycast.forecastservice.exception.ServiceUnavailableException;
import feign.FeignException;
import feign.codec.DecodeException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Service unique pour toutes les interactions avec MS1 (Location Service).
 * Gère la vérification des villes et la récupération de leurs données.
 * 
 * Contrat:
 * - villeId doit être numérique (String "1", "2", etc.)
 * - MS1 retourne un cityId Long et les coordonnées GPS
 * - Erreurs mappées: 400 (bad request), 404 (not found), 409 (conflict), 502 (decode error), 503 (service down)
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class VilleService {

    private final MS1LocationClient ms1Client;

    @Value("${ms1.verification.enabled:true}")
    private boolean ms1VerificationEnabled;

    /**
     * Vérifie qu'une ville existe dans MS1 sans retourner ses données.
     * Lance une exception si la ville n'existe pas ou si l'ID est invalide.
     * 
     * @param villeId L'ID de la ville sous forme de String numérique ("1", "2", etc.)
     * @throws IllegalArgumentException si villeId n'est pas numérique (400 Bad Request)
     * @throws ResourceNotFoundException si la ville n'existe pas dans MS1 (404 Not Found)
     * @throws BadGatewayException si MS1 retourne une réponse invalide (502 Bad Gateway)
     * @throws ServiceUnavailableException si MS1 est indisponible (503 Service Unavailable)
     */
    public void verifier(String villeId) {
        if (!ms1VerificationEnabled) {
            log.debug("[MS3-VilleService] Vérification MS1 désactivée – villeId={} accepté sans validation", villeId);
            return;
        }

        // Valider que villeId est numérique
        Long cityId;
        try {
            cityId = Long.parseLong(villeId);
        } catch (NumberFormatException e) {
            log.warn("[MS3-VilleService] villeId non numérique: {}", villeId);
            throw new IllegalArgumentException("villeId invalide : doit être numérique (ex: \"1\", \"2\"). Reçu: " + villeId);
        }

        // Appeler MS1
        try {
            ms1Client.getVilleById(cityId);
            log.debug("[MS3-VilleService] Ville vérifiée dans MS1: villeId={}", villeId);
        } catch (FeignException.NotFound e) {
            log.warn("[MS3-VilleService] Ville introuvable dans MS1: villeId={}", villeId);
            throw new ResourceNotFoundException("Ville introuvable dans MS1 : " + villeId);
        } catch (FeignException.Conflict e) {
            log.warn("[MS3-VilleService] Conflit lors de la vérification MS1: villeId={}", villeId);
            throw new ConflictException("Conflit lors de la vérification de la ville : " + villeId);
        } catch (DecodeException e) {
            log.error("[MS3-VilleService] MS1 a retourné une réponse invalide pour villeId={}: {}", villeId, e.getMessage());
            throw new BadGatewayException("MS1 a retourné une réponse invalide pour villeId=" + villeId, e);
        } catch (FeignException e) {
            log.error("[MS3-VilleService] MS1 indisponible pour villeId={}: {} {}", villeId, e.status(), e.getMessage());
            throw new ServiceUnavailableException("MS1 indisponible (villeId=" + villeId + ")", e);
        }
    }

    /**
     * Récupère les informations complètes d'une ville depuis MS1.
     * Utilisé lors de la synchronisation pour obtenir les coordonnées GPS.
     * 
     * @param villeId L'ID de la ville sous forme de String numérique ("1", "2", etc.)
     * @return VilleDto avec id, name, latitude, longitude, timezone
     * @throws IllegalArgumentException si villeId n'est pas numérique (400 Bad Request)
     * @throws ResourceNotFoundException si la ville n'existe pas dans MS1 (404 Not Found)
     * @throws BadGatewayException si MS1 retourne une réponse invalide (502 Bad Gateway)
     * @throws ServiceUnavailableException si MS1 est indisponible (503 Service Unavailable)
     */
    public VilleDto getVille(String villeId) {
        // Valider que villeId est numérique
        Long cityId;
        try {
            cityId = Long.parseLong(villeId);
        } catch (NumberFormatException e) {
            log.warn("[MS3-VilleService] villeId non numérique: {}", villeId);
            throw new IllegalArgumentException("villeId invalide : doit être numérique (ex: \"1\", \"2\"). Reçu: " + villeId);
        }

        // Appeler MS1
        try {
            VilleDto ville = ms1Client.getVilleById(cityId);
            log.debug("[MS3-VilleService] Ville récupérée depuis MS1: villeId={}, name={}", villeId, ville.getName());
            return ville;
        } catch (FeignException.NotFound e) {
            log.warn("[MS3-VilleService] Ville introuvable dans MS1: villeId={}", villeId);
            throw new ResourceNotFoundException("Ville introuvable dans MS1 : " + villeId);
        } catch (FeignException.Conflict e) {
            log.warn("[MS3-VilleService] Conflit lors de la récupération MS1: villeId={}", villeId);
            throw new ConflictException("Conflit lors de la récupération de la ville : " + villeId);
        } catch (DecodeException e) {
            log.error("[MS3-VilleService] MS1 a retourné une réponse invalide pour villeId={}: {}", villeId, e.getMessage());
            throw new BadGatewayException("MS1 a retourné une réponse invalide pour villeId=" + villeId, e);
        } catch (FeignException e) {
            log.error("[MS3-VilleService] MS1 indisponible pour villeId={}: {} {}", villeId, e.status(), e.getMessage());
            throw new ServiceUnavailableException("MS1 indisponible (villeId=" + villeId + ")", e);
        }
    }
}
