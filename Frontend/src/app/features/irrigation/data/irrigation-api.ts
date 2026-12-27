import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { catchError, map, Observable, throwError } from 'rxjs';
import { API_BASE_URL } from '../../../core/config/api-config';
import { toApiError } from '../../../core/auth/api-error';
import type {
  Culture,
  Parcelle,
  ParcelleRequest,
  Bilan,
  PageResponse,
  DecisionIrrigation,
  Irrigation,
  IrrigationRequest,
  RapportCampagne,
  Restriction,
  RestrictionRequest,
  StatsAdmin,
  AdminParcelle,
} from './irrigation-models';

@Injectable({ providedIn: 'root' })
export class IrrigationApi {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${API_BASE_URL}/api/irrigation`;

  // --- CATALOGUE (public) ---
  getCultures(): Observable<Culture[]> {
    return this.http.get<Culture[]>(`${this.baseUrl}/cultures`).pipe(
      catchError((err) => throwError(() => toApiError(err))),
    );
  }

  getCulture(id: number): Observable<Culture> {
    return this.http.get<Culture>(`${this.baseUrl}/cultures/${id}`).pipe(
      catchError((err) => throwError(() => toApiError(err))),
    );
  }

  // --- CULTURES (admin) ---
  createCulture(culture: Partial<Culture>): Observable<Culture> {
    return this.http.post<Culture>(`${this.baseUrl}/cultures`, culture).pipe(
      catchError((err) => throwError(() => toApiError(err))),
    );
  }

  updateCulture(id: number, culture: Partial<Culture>): Observable<Culture> {
    return this.http.put<Culture>(`${this.baseUrl}/cultures/${id}`, culture).pipe(
      catchError((err) => throwError(() => toApiError(err))),
    );
  }

  deleteCulture(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/cultures/${id}`).pipe(
      catchError((err) => throwError(() => toApiError(err))),
    );
  }

  // --- PARCELLES (user) ---
  getParcelles(statut?: string): Observable<Parcelle[]> {
    let params = new HttpParams();
    if (statut) params = params.set('statut', statut);
    return this.http.get<Parcelle[]>(`${this.baseUrl}/parcelles`, { params }).pipe(
      catchError((err) => throwError(() => toApiError(err))),
    );
  }

  getParcelle(id: number): Observable<Parcelle> {
    return this.http.get<Parcelle>(`${this.baseUrl}/parcelles/${id}`).pipe(
      catchError((err) => throwError(() => toApiError(err))),
    );
  }

  createParcelle(parcelle: ParcelleRequest): Observable<Parcelle> {
    return this.http.post<Parcelle>(`${this.baseUrl}/parcelles`, parcelle).pipe(
      catchError((err) => throwError(() => toApiError(err))),
    );
  }

  updateParcelle(id: number, parcelle: ParcelleRequest): Observable<Parcelle> {
    return this.http.put<Parcelle>(`${this.baseUrl}/parcelles/${id}`, parcelle).pipe(
      catchError((err) => throwError(() => toApiError(err))),
    );
  }

  deleteParcelle(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/parcelles/${id}`).pipe(
      catchError((err) => throwError(() => toApiError(err))),
    );
  }

  // --- BILANS (user) ---
  calculerBilan(parcelleId: number): Observable<Bilan[]> {
    return this.http.post<Bilan[]>(`${this.baseUrl}/parcelles/${parcelleId}/bilans/calculer`, {}).pipe(
      catchError((err) => throwError(() => toApiError(err))),
    );
  }

  recalculerBilans(parcelleId: number): Observable<{ message: string; nbBilansRecalcules: number }> {
    return this.http.post<{ message: string; nbBilansRecalcules: number }>(`${this.baseUrl}/parcelles/${parcelleId}/bilans/recalculer`, {}).pipe(
      catchError((err) => throwError(() => toApiError(err))),
    );
  }

  getBilans(parcelleId: number, from?: string, to?: string, page = 0, size = 30): Observable<PageResponse<Bilan>> {
    let params = new HttpParams().set('page', page).set('size', size);
    if (from) params = params.set('from', from);
    if (to) params = params.set('to', to);
    return this.http.get<PageResponse<Bilan>>(`${this.baseUrl}/parcelles/${parcelleId}/bilans`, { params }).pipe(
      catchError((err) => throwError(() => toApiError(err))),
    );
  }

  getDernierBilan(parcelleId: number): Observable<Bilan | null> {
    return this.http.get<Bilan>(`${this.baseUrl}/parcelles/${parcelleId}/bilans/dernier`).pipe(
      map((bilan) => bilan || null),
      catchError((err) => throwError(() => toApiError(err))),
    );
  }

  getRapport(parcelleId: number): Observable<RapportCampagne> {
    return this.http.get<RapportCampagne>(`${this.baseUrl}/parcelles/${parcelleId}/rapport`).pipe(
      catchError((err) => throwError(() => toApiError(err))),
    );
  }

  // --- IRRIGATIONS (user) ---
  getIrrigations(parcelleId: number): Observable<Irrigation[]> {
    return this.http.get<Irrigation[]>(`${this.baseUrl}/parcelles/${parcelleId}/irrigations`).pipe(
      catchError((err) => throwError(() => toApiError(err))),
    );
  }

  declareIrrigation(parcelleId: number, irrigation: IrrigationRequest): Observable<Irrigation> {
    return this.http.post<Irrigation>(`${this.baseUrl}/parcelles/${parcelleId}/irrigations`, irrigation).pipe(
      catchError((err) => throwError(() => toApiError(err))),
    );
  }

  deleteIrrigation(parcelleId: number, irrigationId: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/parcelles/${parcelleId}/irrigations/${irrigationId}`).pipe(
      catchError((err) => throwError(() => toApiError(err))),
    );
  }

  updateIrrigation(parcelleId: number, irrigationId: number, irrigation: IrrigationRequest): Observable<Irrigation> {
    return this.http.put<Irrigation>(`${this.baseUrl}/parcelles/${parcelleId}/irrigations/${irrigationId}`, irrigation).pipe(
      catchError((err) => throwError(() => toApiError(err))),
    );
  }

  // --- DÉCISION (user) ---
  getDecision(parcelleId: number): Observable<DecisionIrrigation> {
    return this.http.get<DecisionIrrigation>(`${this.baseUrl}/parcelles/${parcelleId}/decision`).pipe(
      catchError((err) => throwError(() => toApiError(err))),
    );
  }

  // --- RESTRICTIONS (user read, admin write) ---
  getRestrictionsActives(villeId: string): Observable<Restriction[]> {
    return this.http.get<Restriction[]>(`${this.baseUrl}/restrictions/actives`, {
      params: new HttpParams().set('villeId', villeId),
    }).pipe(
      catchError((err) => throwError(() => toApiError(err))),
    );
  }

  getRestrictions(villeId?: string, statut?: string): Observable<Restriction[]> {
    let params = new HttpParams();
    if (villeId) params = params.set('villeId', villeId);
    if (statut) params = params.set('statut', statut);
    return this.http.get<Restriction[]>(`${this.baseUrl}/restrictions`, { params }).pipe(
      catchError((err) => throwError(() => toApiError(err))),
    );
  }

  createRestriction(restriction: RestrictionRequest): Observable<Restriction> {
    return this.http.post<Restriction>(`${this.baseUrl}/restrictions`, restriction).pipe(
      catchError((err) => throwError(() => toApiError(err))),
    );
  }

  updateRestriction(id: number, restriction: RestrictionRequest): Observable<Restriction> {
    return this.http.put<Restriction>(`${this.baseUrl}/restrictions/${id}`, restriction).pipe(
      catchError((err) => throwError(() => toApiError(err))),
    );
  }

  deleteRestriction(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/restrictions/${id}`).pipe(
      catchError((err) => throwError(() => toApiError(err))),
    );
  }

  // --- ADMIN ---
  getStats(): Observable<StatsAdmin> {
    return this.http.get<StatsAdmin>(`${this.baseUrl}/admin/stats`).pipe(
      catchError((err) => throwError(() => toApiError(err))),
    );
  }

  getAdminParcelles(villeId?: string, statut?: string): Observable<AdminParcelle[]> {
    let params = new HttpParams();
    if (villeId) params = params.set('villeId', villeId);
    if (statut) params = params.set('statut', statut);
    return this.http.get<AdminParcelle[]>(`${this.baseUrl}/admin/parcelles`, { params }).pipe(
      catchError((err) => throwError(() => toApiError(err))),
    );
  }

  calculerTousBilans(): Observable<{ message: string; nbBilansCreated: number }> {
    return this.http.post<{ message: string; nbBilansCreated: number }>(`${this.baseUrl}/admin/bilans/calculer`, {}).pipe(
      catchError((err) => throwError(() => toApiError(err))),
    );
  }
}
