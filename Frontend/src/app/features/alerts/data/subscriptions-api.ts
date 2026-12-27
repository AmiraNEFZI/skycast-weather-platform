import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { catchError, Observable, throwError } from 'rxjs';
import { API_BASE_URL } from '../../../core/config/api-config';
import { toApiError } from '../../../core/auth/api-error';

export const notificationChannels = {
  APPLICATION: 'Application',
  COURRIEL: 'Courriel',
} as const;

export type NotificationChannel = keyof typeof notificationChannels;

export interface AlertSubscriptionDto {
  id: string | null;
  regleId: string;
  canal: NotificationChannel;
  active: boolean;
}

@Injectable({ providedIn: 'root' })
export class SubscriptionsApi {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${API_BASE_URL}/api/alertes`;

  lister(): Observable<AlertSubscriptionDto[]> {
    return this.http.get<AlertSubscriptionDto[]>(`${this.baseUrl}/abonnements`)
      .pipe(catchError(this.handleError));
  }

  ajouter(regleId: string, canal: NotificationChannel): Observable<AlertSubscriptionDto> {
    return this.http.post<AlertSubscriptionDto>(
      `${this.baseUrl}/regles/${encodeURIComponent(regleId)}/abonnements?canal=${canal}`,
      {},
    ).pipe(catchError(this.handleError));
  }

  changerEtat(regleId: string, canal: NotificationChannel, active: boolean): Observable<AlertSubscriptionDto> {
    return this.http.put<AlertSubscriptionDto>(
      `${this.baseUrl}/regles/${encodeURIComponent(regleId)}/abonnements/${canal}?active=${active}`,
      {},
    ).pipe(catchError(this.handleError));
  }

  retirer(id: string): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/abonnements/${encodeURIComponent(id)}`)
      .pipe(catchError(this.handleError));
  }

  private readonly handleError = (error: HttpErrorResponse) => throwError(() => toApiError(error));
}
