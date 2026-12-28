import { HttpClient, HttpErrorResponse, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { catchError, Observable, throwError } from 'rxjs';
import { toApiError } from '../../../core/auth/api-error';
import { API_BASE_URL } from '../../../core/config/api-config';
import type {
  ClimatologieMensuelleDto,
  ComparaisonPeriodesDto,
  DeleteCityHistoryResponse,
  EvolutionDto,
  Granularite,
  ImportLogDto,
  ImportRequest,
  ImportResponse,
  IndicateursClimatiquesDto,
  ObservationDto,
  ObservationRequest,
  PageResponse,
  RecordsClimatiquesDto,
  SourceDonnees,
  StatistiquesDto,
  StatutImport,
  VsCurrentDto,
} from './history-models';

@Injectable({ providedIn: 'root' })
export class HistoryApi {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${API_BASE_URL}/api/history`;

  // --- Observations ---

  getObservations(
    villeId: string,
    from: string,
    to: string,
    page = 0,
    size = 10,
  ): Observable<PageResponse<ObservationDto>> {
    return this.request(this.http.get<PageResponse<ObservationDto>>(`${this.baseUrl}/observations`, {
      params: this.params({ villeId, from, to, page, size }),
    }));
  }

  createObservation(request: ObservationRequest): Observable<ObservationDto> {
    return this.request(this.http.post<ObservationDto>(`${this.baseUrl}/observations`, request));
  }

  updateObservation(id: number, request: ObservationRequest): Observable<ObservationDto> {
    return this.request(this.http.put<ObservationDto>(`${this.baseUrl}/observations/${id}`, request));
  }

  deleteObservation(id: number): Observable<void> {
    return this.request(this.http.delete<void>(`${this.baseUrl}/observations/${id}`));
  }

  deleteCityObservations(villeId: string): Observable<DeleteCityHistoryResponse> {
    return this.request(this.http.delete<DeleteCityHistoryResponse>(`${this.baseUrl}/observations`, {
      params: this.params({ villeId }),
    }));
  }

  // --- Analyse climatique ---

  getStats(villeId: string, from: string, to: string): Observable<StatistiquesDto> {
    return this.request(this.http.get<StatistiquesDto>(
      `${this.baseUrl}/cities/${encodeURIComponent(villeId)}/stats`,
      { params: this.params({ from, to }) },
    ));
  }

  getEvolution(
    villeId: string,
    from: string,
    to: string,
    granularite: Granularite,
  ): Observable<EvolutionDto> {
    return this.request(this.http.get<EvolutionDto>(
      `${this.baseUrl}/cities/${encodeURIComponent(villeId)}/evolution`,
      { params: this.params({ from, to, granularite }) },
    ));
  }

  getClimateNormals(villeId: string, from: string, to: string): Observable<ClimatologieMensuelleDto> {
    return this.request(this.http.get<ClimatologieMensuelleDto>(
      `${this.baseUrl}/cities/${encodeURIComponent(villeId)}/climate-normals`,
      { params: this.params({ from, to }) },
    ));
  }

  getRecords(villeId: string): Observable<RecordsClimatiquesDto> {
    return this.request(this.http.get<RecordsClimatiquesDto>(
      `${this.baseUrl}/cities/${encodeURIComponent(villeId)}/records`,
    ));
  }

  getIndicators(villeId: string, from: string, to: string): Observable<IndicateursClimatiquesDto> {
    return this.request(this.http.get<IndicateursClimatiquesDto>(
      `${this.baseUrl}/cities/${encodeURIComponent(villeId)}/indicators`,
      { params: this.params({ from, to }) },
    ));
  }

  getVsCurrent(villeId: string): Observable<VsCurrentDto> {
    return this.request(this.http.get<VsCurrentDto>(
      `${this.baseUrl}/cities/${encodeURIComponent(villeId)}/vs-current`,
    ));
  }

  comparePeriods(
    villeId: string,
    periodAFrom: string,
    periodATo: string,
    periodBFrom: string,
    periodBTo: string,
  ): Observable<ComparaisonPeriodesDto> {
    return this.request(this.http.get<ComparaisonPeriodesDto>(
      `${this.baseUrl}/cities/${encodeURIComponent(villeId)}/compare`,
      { params: this.params({ periodAFrom, periodATo, periodBFrom, periodBTo }) },
    ));
  }

  exportCsv(villeId: string, from?: string, to?: string): Observable<Blob> {
    return this.request(this.http.get(
      `${this.baseUrl}/cities/${encodeURIComponent(villeId)}/export.csv`,
      {
        params: this.params({ from, to }),
        responseType: 'blob',
      },
    ));
  }

  // --- Import et synchronisation ---

  importHistorical(request: ImportRequest): Observable<ImportResponse> {
    return this.request(this.http.post<ImportResponse>(`${this.baseUrl}/import`, request));
  }

  getImports(
    villeId?: string,
    statut?: StatutImport,
    page = 0,
    size = 10,
  ): Observable<PageResponse<ImportLogDto>> {
    return this.request(this.http.get<PageResponse<ImportLogDto>>(`${this.baseUrl}/imports`, {
      params: this.params({ villeId, statut, page, size }),
    }));
  }

  syncCurrent(villeId: string): Observable<ObservationDto> {
    return this.request(this.http.post<ObservationDto>(
      `${this.baseUrl}/cities/${encodeURIComponent(villeId)}/sync-current`,
      {},
    ));
  }

  private params(values: Record<string, string | number | undefined | null>): HttpParams {
    let params = new HttpParams();
    for (const [key, value] of Object.entries(values)) {
      if (value !== undefined && value !== null && value !== '') {
        params = params.set(key, String(value));
      }
    }
    return params;
  }

  private request<T>(request: Observable<T>): Observable<T> {
    return request.pipe(catchError((error: unknown) => {
      if (error instanceof HttpErrorResponse) {
        return throwError(() => toApiError(error));
      }
      return throwError(() => error);
    }));
  }
}
