import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { catchError, Observable, throwError } from 'rxjs';
import { API_BASE_URL } from '../../../core/config/api-config';
import { toApiError } from '../../../core/auth/api-error';

// ── Types matching forecast-service backend ────────────────────────────────

export type ConditionMeteo = 'ENSOLEILLE' | 'PARTIELLEMENT_NUAGEUX' | 'NUAGEUX' | 'BROUILLARD' | 'BRUINE' | 'PLUIE' | 'NEIGE' | 'ORAGE';
export type SourcePrevision = 'OPEN_METEO' | 'MANUELLE';
export type VerdictActivite = 'FAVORABLE' | 'A_SURVEILLER' | 'DEFAVORABLE' | 'INDETERMINE';
export type TypeActivite = 'RANDONNEE' | 'PLAGE' | 'PIQUE_NIQUE' | 'SPORT_EXTERIEUR' | 'COURSE' | 'VELO';

export interface CurrentWeather {
  villeId: string;
  cityName: string;
  temperature: number | null;
  relativeHumidity: number | null;
  windSpeed: number | null;
  weatherCode: number | null;
  condition: string;
  observationTime: string;    // ISO Instant
  cachedAt: string;           // ISO Instant
}

export interface PrevisionHoraire {
  id: string;
  villeId: string;
  dateHeure: string;         // ISO LocalDateTime
  temperature: number | null;
  probabilitePluie: number | null;
  condition: ConditionMeteo;
  source: SourcePrevision;
  modifiePar?: string;
  modifieLe?: string;
}

export interface PrevisionQuotidienne {
  id: string;
  villeId: string;
  date: string;              // ISO LocalDate yyyy-MM-dd
  temperatureMin: number | null;
  temperatureMax: number | null;
  condition: ConditionMeteo;
  source: SourcePrevision;
  modifiePar?: string;
  modifieLe?: string;
}

export interface ActivitePlanifiee {
  id: string;
  villeId: string;
  titre: string;
  typeActivite: TypeActivite;
  dateActivite: string;      // ISO LocalDate
  verdict: VerdictActivite;
  resume: string;
  commentaire?: string;
  creeLe: string;
  modifieLe: string;
}

export interface ActivitePlanifieeRequest {
  villeId: string;
  titre: string;
  typeActivite: TypeActivite;
  dateActivite: string;      // ISO LocalDate yyyy-MM-dd
  commentaire?: string;
}

export interface ConfigurationSynchronisation {
  id: string;
  villeId: string;
  active: boolean;
  frequenceHeures: number;
  joursPrevision: number;
  derniereSynchro?: string;
  statutDerniereSynchro?: string;
  modifiePar?: string;
}

export interface ConfigurationSynchronisationRequest {
  villeId: string;
  active?: boolean;
  frequenceHeures?: number;
  joursPrevision?: number;
}

export interface PrevisionHoraireRequest {
  villeId: string;
  dateHeure: string;         // ISO LocalDateTime
  temperature: number;
  probabilitePluie: number;
  condition: ConditionMeteo;
}

export interface PrevisionQuotidienneRequest {
  villeId: string;
  date: string;              // ISO LocalDate
  temperatureMin: number;
  temperatureMax: number;
  condition: ConditionMeteo;
}

// ── Service ────────────────────────────────────────────────────────────────

@Injectable({ providedIn: 'root' })
export class ForecastApi {
  private readonly http = inject(HttpClient);
  private readonly base = API_BASE_URL;

  // ── Public: Prévisions horaires ──────────────────────────────────────────

  getHoraires(villeId: string): Observable<PrevisionHoraire[]> {
    return this.http
      .get<PrevisionHoraire[]>(`${this.base}/api/forecasts/horaires/${villeId}`)
      .pipe(catchError((e) => throwError(() => toApiError(e))));
  }

  // ── Public: Prévisions quotidiennes ──────────────────────────────────────

  getQuotidiennes(villeId: string): Observable<PrevisionQuotidienne[]> {
    return this.http
      .get<PrevisionQuotidienne[]>(`${this.base}/api/forecasts/quotidiennes/${villeId}`)
      .pipe(catchError((e) => throwError(() => toApiError(e))));
  }

  // ── Public: Météo actuelle (cachée 10 minutes) ──────────────────────────

  getCurrentWeather(villeId: string): Observable<CurrentWeather> {
    return this.http
      .get<CurrentWeather>(`${this.base}/api/forecasts/actuelle/${villeId}`)
      .pipe(catchError((e) => throwError(() => toApiError(e))));
  }

  // ── User: Activités planifiées (CRUD) ────────────────────────────────────

  /** Lister mes activités (token JWT requis) */
  getMesActivites(): Observable<ActivitePlanifiee[]> {
    return this.http
      .get<ActivitePlanifiee[]>(`${this.base}/api/activities/mes`)
      .pipe(catchError((e) => throwError(() => toApiError(e))));
  }

  /** Créer une activité (token JWT requis) */
  creerActivite(request: ActivitePlanifieeRequest): Observable<ActivitePlanifiee> {
    return this.http
      .post<ActivitePlanifiee>(`${this.base}/api/activities`, request)
      .pipe(catchError((e) => throwError(() => toApiError(e))));
  }

  /** Modifier une activité (token JWT requis) */
  modifierActivite(id: string, request: ActivitePlanifieeRequest): Observable<ActivitePlanifiee> {
    return this.http
      .put<ActivitePlanifiee>(`${this.base}/api/activities/${id}`, request)
      .pipe(catchError((e) => throwError(() => toApiError(e))));
  }

  /** Supprimer une activité (token JWT requis) */
  supprimerActivite(id: string): Observable<void> {
    return this.http
      .delete<void>(`${this.base}/api/activities/${id}`)
      .pipe(catchError((e) => throwError(() => toApiError(e))));
  }

  // ── Admin: Configurations de synchronisation ─────────────────────────────

  getSyncConfigs(): Observable<ConfigurationSynchronisation[]> {
    return this.http
      .get<ConfigurationSynchronisation[]>(`${this.base}/api/admin/sync-configs`)
      .pipe(catchError((e) => throwError(() => toApiError(e))));
  }

  createSyncConfig(req: ConfigurationSynchronisationRequest): Observable<ConfigurationSynchronisation> {
    return this.http
      .post<ConfigurationSynchronisation>(`${this.base}/api/admin/sync-configs`, req)
      .pipe(catchError((e) => throwError(() => toApiError(e))));
  }

  updateSyncConfig(id: string, req: ConfigurationSynchronisationRequest): Observable<ConfigurationSynchronisation> {
    return this.http
      .put<ConfigurationSynchronisation>(`${this.base}/api/admin/sync-configs/${id}`, req)
      .pipe(catchError((e) => throwError(() => toApiError(e))));
  }

  deleteSyncConfig(id: string): Observable<void> {
    return this.http
      .delete<void>(`${this.base}/api/admin/sync-configs/${id}`)
      .pipe(catchError((e) => throwError(() => toApiError(e))));
  }

  /** Force la synchronisation immédiate d'une ville */
  forcerSync(villeId: string): Observable<void> {
    return this.http
      .post<void>(`${this.base}/api/admin/sync/${villeId}`, null)
      .pipe(catchError((e) => throwError(() => toApiError(e))));
  }

  // ── Admin: Prévisions horaires (CRUD) ────────────────────────────────────

  getAdminHoraires(villeId?: string): Observable<PrevisionHoraire[]> {
    const params = villeId ? `?villeId=${villeId}` : '';
    return this.http
      .get<PrevisionHoraire[]>(`${this.base}/api/admin/forecasts/horaires${params}`)
      .pipe(catchError((e) => throwError(() => toApiError(e))));
  }

  createHoraire(req: PrevisionHoraireRequest): Observable<PrevisionHoraire> {
    return this.http
      .post<PrevisionHoraire>(`${this.base}/api/admin/forecasts/horaires`, req)
      .pipe(catchError((e) => throwError(() => toApiError(e))));
  }

  updateHoraire(id: string, req: PrevisionHoraireRequest): Observable<PrevisionHoraire> {
    return this.http
      .put<PrevisionHoraire>(`${this.base}/api/admin/forecasts/horaires/${id}`, req)
      .pipe(catchError((e) => throwError(() => toApiError(e))));
  }

  deleteHoraire(id: string): Observable<void> {
    return this.http
      .delete<void>(`${this.base}/api/admin/forecasts/horaires/${id}`)
      .pipe(catchError((e) => throwError(() => toApiError(e))));
  }

  // ── Admin: Prévisions quotidiennes (CRUD) ─────────────────────────────────

  getAdminQuotidiennes(villeId?: string): Observable<PrevisionQuotidienne[]> {
    const params = villeId ? `?villeId=${villeId}` : '';
    return this.http
      .get<PrevisionQuotidienne[]>(`${this.base}/api/admin/forecasts/quotidiennes${params}`)
      .pipe(catchError((e) => throwError(() => toApiError(e))));
  }

  createQuotidienne(req: PrevisionQuotidienneRequest): Observable<PrevisionQuotidienne> {
    return this.http
      .post<PrevisionQuotidienne>(`${this.base}/api/admin/forecasts/quotidiennes`, req)
      .pipe(catchError((e) => throwError(() => toApiError(e))));
  }

  updateQuotidienne(id: string, req: PrevisionQuotidienneRequest): Observable<PrevisionQuotidienne> {
    return this.http
      .put<PrevisionQuotidienne>(`${this.base}/api/admin/forecasts/quotidiennes/${id}`, req)
      .pipe(catchError((e) => throwError(() => toApiError(e))));
  }

  deleteQuotidienne(id: string): Observable<void> {
    return this.http
      .delete<void>(`${this.base}/api/admin/forecasts/quotidiennes/${id}`)
      .pipe(catchError((e) => throwError(() => toApiError(e))));
  }

  /** Purge toutes les prévisions d'une ville */
  purgerVille(villeId: string): Observable<void> {
    return this.http
      .delete<void>(`${this.base}/api/admin/forecasts/villes/${villeId}`)
      .pipe(catchError((e) => throwError(() => toApiError(e))));
  }
}
