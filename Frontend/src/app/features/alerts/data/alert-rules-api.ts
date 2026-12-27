import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { catchError, Observable, throwError } from 'rxjs';
import { API_BASE_URL } from '../../../core/config/api-config';
import { toApiError } from '../../../core/auth/api-error';

export const alertMetrics = {
  TEMPERATURE: { label: 'Température prévue', unit: '°C' },
  PROBABILITE_PLUIE: { label: 'Probabilité de pluie prévue', unit: '%' },
  AQI: { label: 'Qualité de l’air (AQI)', unit: 'AQI' },
  UV: { label: 'Indice UV', unit: 'UV' },
} as const;

export const alertOperators = {
  SUPERIEUR: 'supérieur à',
  SUPERIEUR_OU_EGAL: 'supérieur ou égal à',
  INFERIEUR: 'inférieur à',
  INFERIEUR_OU_EGAL: 'inférieur ou égal à',
} as const;

export type AlertMetric = keyof typeof alertMetrics;
export type AlertOperator = keyof typeof alertOperators;

export interface AlertRuleDto {
  id: string;
  createurId: string;
  localisationId: number;
  mesure: AlertMetric;
  operateur: AlertOperator;
  seuil: number;
  unite: string;
  active: boolean;
}

export interface AlertRuleRequest {
  localisationId: number;
  mesure: AlertMetric;
  operateur: AlertOperator;
  seuil: number;
  active: boolean;
}

@Injectable({ providedIn: 'root' })
export class AlertRulesApi {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${API_BASE_URL}/api/alertes/regles`;

  lister(): Observable<AlertRuleDto[]> {
    return this.http.get<AlertRuleDto[]>(this.baseUrl).pipe(catchError(this.handleError));
  }

  creer(request: AlertRuleRequest): Observable<AlertRuleDto> {
    return this.http.post<AlertRuleDto>(this.baseUrl, request).pipe(catchError(this.handleError));
  }

  modifier(id: string, request: AlertRuleRequest): Observable<AlertRuleDto> {
    return this.http.put<AlertRuleDto>(`${this.baseUrl}/${encodeURIComponent(id)}`, request)
      .pipe(catchError(this.handleError));
  }

  changerActivation(id: string, active: boolean): Observable<AlertRuleDto> {
    return this.http.patch<AlertRuleDto>(
      `${this.baseUrl}/${encodeURIComponent(id)}/activation?active=${active}`,
      {},
    ).pipe(catchError(this.handleError));
  }

  supprimer(id: string): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/${encodeURIComponent(id)}`)
      .pipe(catchError(this.handleError));
  }

  private readonly handleError = (error: HttpErrorResponse) => throwError(() => toApiError(error));
}
