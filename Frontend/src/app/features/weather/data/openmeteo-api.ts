import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { map, Observable } from 'rxjs';
import { API_BASE_URL } from '../../../core/config/api-config';

export interface OpenMeteoData {
  latitude: number;
  longitude: number;
  timezone: string;
  current: {
    temperature_2m: number;
    relative_humidity_2m: number;
    weather_code: number;
    wind_speed_10m: number;
  };
}

export interface NearbyCityResponse {
  city: {
    id: string;
    villeId: string;
    name: string;
    latitude: number;
    longitude: number;
    country: string;
    timezone: string;
  };
  distanceKm: number;
}

@Injectable({ providedIn: 'root' })
export class OpenMeteoApi {
  private http = inject(HttpClient);
  private readonly OPENMETEO_URL = 'https://api.open-meteo.com/v1/forecast';
  private readonly MS1_URL = API_BASE_URL + '/cities';

  /**
   * Récupérer la météo actuelle pour des coordonnées via OpenMeteo
   */
  getCurrentWeather(latitude: number, longitude: number): Observable<OpenMeteoData> {
    const params = new HttpParams()
      .set('latitude', latitude.toString())
      .set('longitude', longitude.toString())
      .set('current', 'temperature_2m,relative_humidity_2m,weather_code,wind_speed_10m')
      .set('timezone', 'auto');

    return this.http.get<OpenMeteoData>(this.OPENMETEO_URL, { params });
  }

  /**
   * Trouver la ville la plus proche via MS1
   * MS1 cherchera dans OpenMeteo si nécessaire et la sauvegarde
   */
  getNearbyCity(latitude: number, longitude: number, radiusKm: number = 50): Observable<NearbyCityResponse | null> {
    const params = new HttpParams()
      .set('latitude', latitude.toString())
      .set('longitude', longitude.toString())
      .set('radius', radiusKm.toString());

    return this.http.get<NearbyCityResponse[]>(`${this.MS1_URL}/nearby`, { params }).pipe(
      map(results => results && results.length > 0 ? results[0] : null)
    );
  }

  /**
   * Convertir le code WMO météo en condition locale
   */
  static mapWeatherCode(code: number): 'ENSOLEILLE' | 'NUAGEUX' | 'PLUIE' {
    // WMO Weather interpretation codes
    if (code === 0 || code === 1) return 'ENSOLEILLE'; // Clear, Mainly clear
    if (code === 2 || code === 3 || code === 45 || code === 48) return 'NUAGEUX'; // Partly cloudy, Overcast, Foggy
    if (code >= 51 && code <= 99) return 'PLUIE'; // All precipitation codes
    return 'ENSOLEILLE'; // Default
  }
}
