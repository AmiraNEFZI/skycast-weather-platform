import { inject, Injectable } from '@angular/core';
import { catchError, map, Observable, of } from 'rxjs';
import { ForecastApi } from '../../forecasts/data/forecast-api';
import type { Observation, Condition } from './weather';

/**
 * Real weather service that calls MS3 /api/forecasts/actuelle/{villeId}.
 * No fallback to mock data - returns null if backend fails.
 */
@Injectable({ providedIn: 'root' })
export class WeatherReal {
  private readonly api = inject(ForecastApi);

  /**
   * Get current weather for a city from MS3.
   * Returns null if city not found or backend unavailable.
   */
  current(cityId: string): Observable<Observation | null> {
    return this.api.getCurrentWeather(cityId).pipe(
      map((data) => {
        if (!data || data.temperature === null) return null;
        
        return {
          cityId,
          temperatureC: data.temperature,
          humidityPercent: data.relativeHumidity,
          windKmh: data.windSpeed,
          condition: this.mapCondition(data.condition),
          observedAt: data.observationTime,
          stale: false, // Backend caches 10min, always fresh
        };
      }),
      catchError((error) => {
        console.error(`[WeatherReal] Failed to fetch current weather for ${cityId}:`, error);
        return of(null); // Return null instead of throwing
      })
    );
  }

  /**
   * Map backend condition to frontend Condition type.
   * Default to ENSOLEILLE if unknown.
   */
  private mapCondition(backendCondition: string): Condition {
    const upper = backendCondition.toUpperCase();
    if (upper.includes('NUAGEUX') || upper === 'NUAGEUX' || upper === 'PARTIELLEMENT_NUAGEUX') return 'NUAGEUX';
    if (upper.includes('PLUIE') || upper === 'PLUIE' || upper === 'BRUINE' || upper === 'ORAGE') return 'PLUIE';
    return 'ENSOLEILLE'; // Default for ENSOLEILLE, BROUILLARD, NEIGE, etc.
  }
}
