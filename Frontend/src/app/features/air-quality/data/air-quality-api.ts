import { HttpClient, HttpErrorResponse, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { catchError, map, Observable, of, throwError } from 'rxjs';
import { toApiError } from '../../../core/auth/api-error';
import { API_BASE_URL } from '../../../core/config/api-config';
import type { AirAverage, AirPeriod, AirPort, AirReading } from './air-quality';
import type { CityId } from '../../locations/location';

interface AirReadingDto {
  villeId: number;
  timestamp: string;
  usAqi: number | null;
  pm25: number | null;
  pm10: number | null;
  uvIndex: number | null;
  source?: 'OPEN_METEO' | 'MANUAL';
}

export interface AirAdminRequest {
  villeId: number;
  timestamp: string;
  usAqi: number;
  pm25: number;
  pm10: number;
  uvIndex: number;
}

@Injectable({ providedIn: 'root' })
export class AirQualityApi implements AirPort {
  private readonly http = inject(HttpClient);
  private readonly url = `${API_BASE_URL}/api/air-quality`;

  current(id: CityId): Observable<AirReading | null> {
    return this.http.get<AirReadingDto>(`${this.url}/current/${Number(id)}/auto`).pipe(
      map((dto) => this.toReading(dto)),
      catchError((error: HttpErrorResponse) =>
        error.status === 404 ? of(null) : throwError(() => toApiError(error)),
      ),
    );
  }

  history(id: CityId, period: AirPeriod): Observable<readonly AirReading[]> {
    const hours = period === '7d' ? 168 : 24;
    const params = new HttpParams().set('hours', hours);

    return this.http
      .get<AirReadingDto[]>(`${this.url}/history/${Number(id)}`, { params })
      .pipe(
        map((rows) => rows.map((row) => this.toReading(row))),
        catchError((error: HttpErrorResponse) => throwError(() => toApiError(error))),
      );
  }

  average(id: CityId): Observable<AirAverage> {
    return this.history(id, '24h').pipe(
      map((rows) => {
        const values = rows
          .map((row) => row.values.aqi)
          .filter((value): value is number => value !== null);

        return {
          value: values.length
            ? values.reduce((sum, value) => sum + value, 0) / values.length
            : null,
          count: values.length,
        };
      }),
    );
  }

  sync(id: CityId): Observable<AirReadingDto> {
    return this.http
      .post<AirReadingDto>(`${this.url}/sync/${Number(id)}`, null)
      .pipe(catchError((error: HttpErrorResponse) => throwError(() => toApiError(error))));
  }

  adminReadings(id: CityId): Observable<AirReadingDto[]> {
    const params = new HttpParams().set('hours', 168);

    return this.http
      .get<AirReadingDto[]>(`${this.url}/history/${Number(id)}`, { params })
      .pipe(catchError((error: HttpErrorResponse) => throwError(() => toApiError(error))));
  }

  create(request: AirAdminRequest): Observable<AirReadingDto> {
    return this.http
      .post<AirReadingDto>(`${this.url}/releves`, request)
      .pipe(catchError((error: HttpErrorResponse) => throwError(() => toApiError(error))));
  }

  update(
    id: CityId,
    timestamp: string,
    request: AirAdminRequest,
  ): Observable<AirReadingDto> {
    return this.http
      .put<AirReadingDto>(
        `${this.url}/releves/${Number(id)}/${encodeURIComponent(timestamp)}`,
        request,
      )
      .pipe(catchError((error: HttpErrorResponse) => throwError(() => toApiError(error))));
  }

  remove(id: CityId, timestamp: string): Observable<void> {
    return this.http
      .delete<void>(`${this.url}/releves/${Number(id)}/${encodeURIComponent(timestamp)}`)
      .pipe(catchError((error: HttpErrorResponse) => throwError(() => toApiError(error))));
  }

  private toReading(dto: AirReadingDto): AirReading {
    return {
      cityId: String(dto.villeId),
      timestamp: dto.timestamp,
      values: {
        aqi: dto.usAqi,
        pm25: dto.pm25,
        pm10: dto.pm10,
        uv: dto.uvIndex,
      },
    };
  }
}
