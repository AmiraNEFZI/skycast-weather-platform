import { ApplicationConfig, inject, provideAppInitializer, provideBrowserGlobalErrorListeners } from '@angular/core';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { provideRouter } from '@angular/router';
import { routes } from './app.routes';
import { DEMO_CONFIG, LOCAL_DEMO_CONFIG } from './core/config/demo-config';
import { PreferencesData } from './features/favorites/data/preferences';
import { RemotePreferencesData } from './features/favorites/data/remote-preferences';
import { ActivitiesData } from './features/forecasts/activities/activities';
import { RemoteActivitiesData } from './features/forecasts/activities/remote-activities';
import { ACCOUNT_DEFAULT_CITY } from './features/locations/data/active-city-store';
import { LOCATIONS_BACKEND } from './features/locations/data/location-config';
import { authInterceptor } from './core/auth/auth-interceptor';
import { KeycloakService } from './core/auth/keycloak-service';
import { PostLoginRedirect } from './core/auth/post-login-redirect';
import { AUTH_MODE } from './core/config/api-config';

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideRouter(routes),
    provideHttpClient(withInterceptors([authInterceptor])),
    provideAppInitializer(() => {
      if (AUTH_MODE === 'keycloak') {
        // Initialize Keycloak and post-login redirect
        inject(PostLoginRedirect);
        return inject(KeycloakService).init();
      }
      return Promise.resolve();
    }),
    { provide: DEMO_CONFIG, useValue: LOCAL_DEMO_CONFIG },
    // Mode Keycloak : les favoris et préférences viennent de MS4 ; mode démo : données locales.
    ...(AUTH_MODE === 'keycloak' ? [
      { provide: PreferencesData, useExisting: RemotePreferencesData },
      { provide: ActivitiesData, useExisting: RemoteActivitiesData },
    ] : []),
    { provide: ACCOUNT_DEFAULT_CITY, useFactory: () => inject(PreferencesData).defaultCity },
    { provide: LOCATIONS_BACKEND, useValue: AUTH_MODE === 'keycloak' ? 'api' : 'demo' },
  ],
};
