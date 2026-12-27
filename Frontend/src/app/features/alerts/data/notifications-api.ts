import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';

import { API_BASE_URL } from '../../../core/config/api-config';

export interface NotificationApi {
  id: string;
  utilisateurId: string;
  type: string;
  message: string;
  dateCreation: string;
  lue: boolean;
  referenceId: string;
}

export interface CompteurNotificationsApi {
  nombre: number;
}

@Injectable({
  providedIn: 'root',
})
export class NotificationsApi {
  private readonly http = inject(HttpClient);

  private readonly baseUrl =
    `${API_BASE_URL}/api/notifications`;

  lister(): Observable<NotificationApi[]> {
    return this.http.get<NotificationApi[]>(this.baseUrl);
  }

  consulter(id: string): Observable<NotificationApi> {
    return this.http.get<NotificationApi>(
      `${this.baseUrl}/${encodeURIComponent(id)}`,
    );
  }

  compterNonLues(): Observable<CompteurNotificationsApi> {
    return this.http.get<CompteurNotificationsApi>(
      `${this.baseUrl}/non-lues/count`,
    );
  }

  marquerCommeLue(id: string): Observable<NotificationApi> {
    return this.http.patch<NotificationApi>(
      `${this.baseUrl}/${encodeURIComponent(id)}/lecture`,
      {},
    );
  }
}
