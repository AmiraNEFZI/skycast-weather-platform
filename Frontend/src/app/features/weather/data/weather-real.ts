import { Injectable, inject } from '@angular/core';
import { Observable, forkJoin, of } from 'rxjs';
import { map, catchError } from 'rxjs/operators';
import { OpenMeteoApi } from './openmeteo-api';
import { Observation, Condition } from './weather';

/**
 * Service pour récupérer la météo réelle basée sur les coordonnées GPS
 * 
 * Flow:
 * 1. User selects GPS position
 * 2. Call MS1 /cities/nearby to find nearest city (MS1 uses OpenMeteo if needed)
 * 3. Get villeId from MS1
 * 4. Get real weather from OpenMeteo
 * 5. Admin then configures sync in MS3 backoffice with that villeId
 */
@Injectable({ providedIn: 'root' })
export class RealWeatherService {
  private openMeteo = inject(OpenMeteoApi);

  /**
   * Récupérer la météo pour une position GPS
   * 1. Cherche la ville la plus proche via MS1
   * 2. Récupère la météo actuelle via OpenMeteo
   */
  getWeatherByCoordinates(latitude: number, longitude: number): Observable<{
    observation: Observation | null;
    villeId: string | null;
    cityName: string | null;
  }> {
    return forkJoin({
      weather: this.openMeteo.getCurrentWeather(latitude, longitude).pipe(
        catchError(err => {
          console.error('Erreur OpenMeteo:', err);
          return of(null);
        })
      ),
      nearbyCity: this.openMeteo.getNearbyCity(latitude, longitude).pipe(
        catchError(err => {
          console.error('Erreur MS1 nearby:', err);
          return of(null);
        })
      )
    }).pipe(
      map(({ weather, nearbyCity }) => {
        const observation = weather ? {
          cityId: nearbyCity?.city.villeId || 'gps' as any,
          temperatureC: weather.current.temperature_2m,
          humidityPercent: weather.current.relative_humidity_2m,
          windKmh: weather.current.wind_speed_10m,
          condition: OpenMeteoApi.mapWeatherCode(weather.current.weather_code) as Condition,
          observedAt: new Date().toISOString(),
          stale: false
        } as Observation : null;

        return {
          observation,
          villeId: nearbyCity?.city.villeId || null,
          cityName: nearbyCity?.city.name || `${latitude.toFixed(2)}, ${longitude.toFixed(2)}`
        };
      })
    );
  }
}
