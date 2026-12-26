import { Injectable, signal } from '@angular/core';

export interface UserLocation {
  latitude: number;
  longitude: number;
  accuracy: number;
  city?: string;
  timestamp: Date;
}

@Injectable({ providedIn: 'root' })
export class GeolocationService {
  private readonly userLocation = signal<UserLocation | null>(null);
  private readonly error = signal<string | null>(null);
  private readonly loading = signal(false);

  readonly location = this.userLocation.asReadonly();
  readonly locationError = this.error.asReadonly();
  readonly isLoading = this.loading.asReadonly();

  /**
   * Obtenir la position actuelle de l'utilisateur
   */
  async getCurrentPosition(): Promise<UserLocation | null> {
    if (!navigator.geolocation) {
      this.error.set('La géolocalisation n\'est pas supportée par votre navigateur');
      return null;
    }

    this.loading.set(true);
    this.error.set(null);

    try {
      const position = await new Promise<GeolocationPosition>((resolve, reject) => {
        navigator.geolocation.getCurrentPosition(resolve, reject, {
          enableHighAccuracy: true,
          timeout: 10000,
          maximumAge: 300000 // 5 minutes
        });
      });

      const userLoc: UserLocation = {
        latitude: position.coords.latitude,
        longitude: position.coords.longitude,
        accuracy: position.coords.accuracy,
        timestamp: new Date()
      };

      // Trouver la ville la plus proche
      userLoc.city = this.findNearestCity(userLoc.latitude, userLoc.longitude);

      this.userLocation.set(userLoc);
      return userLoc;

    } catch (err: any) {
      let errorMsg = 'Impossible d\'obtenir votre position';
      
      if (err.code === 1) {
        errorMsg = 'Vous avez refusé l\'accès à votre position';
      } else if (err.code === 2) {
        errorMsg = 'Position indisponible';
      } else if (err.code === 3) {
        errorMsg = 'Délai d\'attente dépassé';
      }

      this.error.set(errorMsg);
      return null;

    } finally {
      this.loading.set(false);
    }
  }

  /**
   * Trouver la ville tunisienne la plus proche
   */
  private findNearestCity(lat: number, lng: number): string {
    const cities = [
      { name: 'Tunis', lat: 36.8065, lng: 10.1815 },
      { name: 'Nabeul', lat: 36.4561, lng: 10.7357 },
      { name: 'Sousse', lat: 35.8256, lng: 10.6084 },
      { name: 'Sfax', lat: 34.7406, lng: 10.7603 },
      { name: 'Monastir', lat: 35.777, lng: 10.8262 },
      { name: 'La Marsa', lat: 36.8782, lng: 10.3247 },
      { name: 'Ariana', lat: 36.8625, lng: 10.1956 },
    ];

    let nearest = cities[0];
    let minDistance = this.calculateDistance(lat, lng, nearest.lat, nearest.lng);

    for (const city of cities) {
      const distance = this.calculateDistance(lat, lng, city.lat, city.lng);
      if (distance < minDistance) {
        minDistance = distance;
        nearest = city;
      }
    }

    return nearest.name;
  }

  /**
   * Calculer la distance entre deux points (formule Haversine)
   */
  private calculateDistance(lat1: number, lon1: number, lat2: number, lon2: number): number {
    const R = 6371; // Rayon de la Terre en km
    const dLat = this.toRad(lat2 - lat1);
    const dLon = this.toRad(lon2 - lon1);
    
    const a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
              Math.cos(this.toRad(lat1)) * Math.cos(this.toRad(lat2)) *
              Math.sin(dLon / 2) * Math.sin(dLon / 2);
    
    const c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    return R * c;
  }

  private toRad(degrees: number): number {
    return degrees * (Math.PI / 180);
  }

  /**
   * Obtenir le timezone de la Tunisie
   */
  getTunisiaTimezone(): string {
    return 'Africa/Tunis';
  }

  /**
   * Obtenir l'heure actuelle en Tunisie
   */
  getTunisiaTime(): Date {
    return new Date(new Date().toLocaleString('en-US', { timeZone: 'Africa/Tunis' }));
  }

  /**
   * Formater l'heure tunisienne
   */
  formatTunisiaTime(format: 'short' | 'long' = 'short'): string {
    const options: Intl.DateTimeFormatOptions = format === 'short' 
      ? { hour: '2-digit', minute: '2-digit', timeZone: 'Africa/Tunis' }
      : { 
          weekday: 'long', 
          year: 'numeric', 
          month: 'long', 
          day: 'numeric',
          hour: '2-digit', 
          minute: '2-digit',
          timeZone: 'Africa/Tunis' 
        };

    return new Date().toLocaleString('fr-TN', options);
  }
}
