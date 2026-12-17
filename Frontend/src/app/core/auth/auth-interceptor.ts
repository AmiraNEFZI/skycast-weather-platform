import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { from, switchMap } from 'rxjs';
import { API_BASE_URL } from '../config/api-config';
import { KeycloakService } from './keycloak-service';

export const authInterceptor: HttpInterceptorFn = (req, next) => {
  // N'ajouter le jeton que pour les requêtes vers l'API backend
  if (!req.url.startsWith(API_BASE_URL)) {
    return next(req);
  }

  const keycloak = inject(KeycloakService);
  
  // Obtenir un jeton frais
  return from(keycloak.freshToken()).pipe(
    switchMap((token) => {
      if (token) {
        req = req.clone({
          setHeaders: {
            Authorization: `Bearer ${token}`,
          },
        });
      }
      return next(req);
    }),
  );
};
