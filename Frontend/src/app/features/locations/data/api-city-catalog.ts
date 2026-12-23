import { inject, Injectable } from '@angular/core';
import { catchError, map, Observable, of, throwError } from 'rxjs';
import { ApiError } from '../../../core/auth/api-error';
import { City, CityId, Coordinates, NearbyCity } from '../location';
import type { CityCatalog } from './city-catalog';
import { LocationCatalogRevision } from './location-config';
import { LocationApi } from './location-api';
import type { CityDto } from './location-models';

/**
 * Implémentation HTTP de CityCatalog branchée sur MS1.
 * - `City.id` est l'identifiant projet numérique MS1 sérialisé en chaîne.
 * - `find` accepte un id numérique (GET /cities/{id}) ou un slug legacy (GET /cities/by-ville/{slug}).
 * - `search('')` renvoie le cache local, MS1 n'exposant pas de liste publique complète.
 */
@Injectable({ providedIn: 'root' })
export class ApiCityCatalog implements CityCatalog {
  private readonly api = inject(LocationApi);
  private readonly cache = new Map<CityId, City>();
  readonly changes = inject(LocationCatalogRevision).changes;

  search(query: string): Observable<readonly City[]> {
    const term = query.trim();
    if (!term) return of([...this.cache.values()]);
    // MS1 impose @Size(min = 2) sur GET /cities?name=
    if (term.length < 2) return of([]);
    return this.api.searchCities(term).pipe(map((rows) => {
      const cities = rows.map((row) => this.mapCity(row));
      this.remember(cities);
      return cities;
    }));
  }

  find(id: CityId): Observable<City | undefined> {
    const request = /^\d+$/.test(id)
      ? this.api.getCity(Number(id))
      : this.api.getCityByVilleId(id);
    return request.pipe(
      map((row) => {
        const city = this.mapCity(row);
        this.cache.set(city.id, city);
        return city;
      }),
      catchError((error: unknown) => error instanceof ApiError && error.status === 404
        ? of(undefined)
        : throwError(() => error)),
    );
  }

  nearby(center: Coordinates, radiusKm: number, excludedId?: CityId): Observable<readonly NearbyCity[]> {
    return this.api.getNearby(center.latitude, center.longitude, radiusKm).pipe(map((rows) => {
      const entries = rows.map((row) => ({ city: this.mapCity(row.city), distanceKm: row.distanceKm }));
      this.remember(entries.map((entry) => entry.city));
      return entries.filter((entry) => entry.city.id !== excludedId);
    }));
  }

  private mapCity(row: CityDto): City {
    return {
      id: String(row.id),
      name: row.name,
      country: row.country,
      latitude: row.latitude,
      longitude: row.longitude,
      timezone: row.timezone,
    };
  }

  private remember(cities: readonly City[]): void {
    for (const city of cities) this.cache.set(city.id, city);
  }
}
