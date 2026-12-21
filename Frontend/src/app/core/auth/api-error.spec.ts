import { HttpErrorResponse } from '@angular/common/http';
import { describe, expect, it } from 'vitest';
import { toApiError } from './api-error';

describe('toApiError', () => {
  it('gère status 0 (serveur injoignable)', () => {
    const httpError = new HttpErrorResponse({ status: 0 });
    const apiError = toApiError(httpError);
    
    expect(apiError.status).toBe(0);
    expect(apiError.message).toBe('Serveur injoignable. Vérifiez que la Gateway est démarrée.');
  });

  it('gère status 401 (non authentifié)', () => {
    const httpError = new HttpErrorResponse({ status: 401 });
    const apiError = toApiError(httpError);
    
    expect(apiError.status).toBe(401);
    expect(apiError.message).toBe('Session expirée : reconnectez-vous.');
  });

  it('gère status 409 avec message serveur', () => {
    const httpError = new HttpErrorResponse({
      status: 409,
      error: { message: 'Cette culture est utilisée par des parcelles.' },
    });
    const apiError = toApiError(httpError);
    
    expect(apiError.status).toBe(409);
    expect(apiError.message).toBe('Cette culture est utilisée par des parcelles.');
  });
});
