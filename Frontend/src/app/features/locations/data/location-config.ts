import { Injectable, InjectionToken, signal } from '@angular/core';

/**
 * Source du catalogue géographique (MS1 location-service).
 * - 'demo' : fixtures locales (valeur par défaut pour les tests et le mode démo)
 * - 'api'  : appels HTTP vers MS1 via la Gateway
 */
export type LocationsBackend = 'api' | 'demo';

export const LOCATIONS_BACKEND = new InjectionToken<LocationsBackend>('Source du catalogue MS1', {
  providedIn: 'root',
  factory: () => 'demo',
});

/**
 * Incrémenté après chaque mutation admin MS1 pour que la ville active et
 * les tableaux du catalogue se rechargent automatiquement.
 */
@Injectable({ providedIn: 'root' })
export class LocationCatalogRevision {
  private readonly version = signal(0);
  readonly changes = this.version.asReadonly();

  bump(): void {
    this.version.update((value) => value + 1);
  }
}
