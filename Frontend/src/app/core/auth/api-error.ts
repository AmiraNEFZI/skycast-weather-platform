import { HttpErrorResponse } from '@angular/common/http';

/**
 * Erreur API typée avec le statut HTTP.
 */
export class ApiError extends Error {
  constructor(
    message: string,
    public readonly status: number,
  ) {
    super(message);
    this.name = 'ApiError';
  }
}

/**
 * Convertit une erreur HTTP en ApiError avec un message lisible en français.
 * Le backend renvoie {timestamp, status, error, message, path}.
 */
export function toApiError(err: HttpErrorResponse): ApiError {
  const status = err.status;
  
  // Lire le message depuis err.error.message (backend Spring Boot)
  // ou err.error.detail (ProblemDetail RFC 9457 utilisé par MS1)
  const backendMessage = err.error?.message ?? err.error?.detail;
  
  // Messages par défaut selon le code HTTP
  let message: string;
  
  switch (status) {
    case 0:
      message = 'Serveur injoignable. Vérifiez que la Gateway est démarrée.';
      break;
    case 401:
      message = 'Session expirée : reconnectez-vous.';
      break;
    case 403:
      message = 'Accès refusé.';
      break;
    case 404:
      message = 'Ressource introuvable.';
      break;
    case 400:
    case 409:
      // Utiliser le message du serveur (validation, conflit)
      message = backendMessage || 'Requête invalide.';
      break;
    case 503:
      message = 'Service momentanément indisponible.';
      break;
    default:
      message = backendMessage || `Erreur serveur (${status}).`;
  }
  
  return new ApiError(message, status);
}
