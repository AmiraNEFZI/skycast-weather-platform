import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { API_BASE_URL } from '../config/api-config';

export interface AdminStatistics {
  totaux: {
    previsionsHoraires: number;
    previsionsQuotidiennes: number;
    activites: number;
    configurationsActives: number;
    utilisateursDistincts: number;
  };
  activitesParType: Array<{ type: string; count: number }>;
  activitesParVerdict: Array<{ verdict: string; count: number }>;
  previsionsParVille: Array<{ villeId: string; villeNom: string; countHoraires: number; countQuotidiennes: number }>;
  synchronisation: {
    tauxSucces: number;
    totalSyncs: number;
    syncsReussies: number;
    syncsEchouees: number;
    echecsRecents: Array<{
      id: string;
      villeId: string;
      villeNom: string;
      dateDebut: string;
      succes: boolean;
      messageErreur: string;
    }>;
  };
  evenementsRecents: Array<{
    type: string;
    entite: string;
    description: string;
    date: string;
    utilisateur: string;
  }>;
  comparaison: {
    periodeActuelle: {
      activites: number;
      previsionsHoraires: number;
      previsionsQuotidiennes: number;
      synchronisations: number;
    };
    periodePrecedente: {
      activites: number;
      previsionsHoraires: number;
      previsionsQuotidiennes: number;
      synchronisations: number;
    };
    tendances: {
      activitesEvolution: number;
      previsionsHorairesEvolution: number;
      previsionsQuotidiennesEvolution: number;
      synchronisationsEvolution: number;
    };
  };
  dateMiseAJour: string;
}

@Injectable({ providedIn: 'root' })
export class AdminApiService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${API_BASE_URL}/api/admin`;

  getStatistics(period: string = 'today', customStart?: string, customEnd?: string): Observable<AdminStatistics> {
    let params = new HttpParams().set('period', period);
    if (customStart) params = params.set('customStart', customStart);
    if (customEnd) params = params.set('customEnd', customEnd);
    return this.http.get<AdminStatistics>(`${this.baseUrl}/statistics`, { params });
  }

  syncAll(): Observable<void> {
    return this.http.post<void>(`${this.baseUrl}/sync-all`, {});
  }

  syncCity(villeId: string): Observable<void> {
    return this.http.post<void>(`${this.baseUrl}/sync/${villeId}`, {});
  }
}
