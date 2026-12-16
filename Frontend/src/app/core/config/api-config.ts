/**
 * Configuration de l'API SkyCast et du mode d'authentification.
 *
 * AUTH_MODE :
 * - 'demo' : profils fictifs (Visiteur, Amel, Karim, Lina), aucune connexion Keycloak
 * - 'keycloak' : authentification réelle via Keycloak
 *
 * Pour revenir en mode démo sans Keycloak, changez AUTH_MODE en 'demo'.
 * ⚠️ Ne commitez PAS ce changement : chaque développeur choisit son mode localement.
 */

export const API_BASE_URL = 'http://localhost:8000';

export const KEYCLOAK_CONFIG = {
  url: 'http://localhost:8080',
  realm: 'SkyCast',
  clientId: 'skycast-frontend',
} as const;

/** 'keycloak' = vraie authentification ; 'demo' = profils fictifs d'origine. */
export const AUTH_MODE: 'demo' | 'keycloak' = 'keycloak';
