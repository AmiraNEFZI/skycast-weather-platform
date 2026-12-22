import { HttpClient, HttpErrorResponse, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { catchError, Observable, tap, throwError } from 'rxjs';
import { toApiError } from '../../../core/auth/api-error';
import { API_BASE_URL } from '../../../core/config/api-config';
import { LocationCatalogRevision } from './location-config';
import type {
  CityDto,
  CityRequestDto,
  CityValidationRequestDto,
  CountryDto,
  CountryRequestDto,
  DuplicateDetectionRequestDto,
  DuplicateGroupDto,
  GeocodingResultDto,
  LocationPage,
  NearbyCityDto,
  RestrictionDto,
  TimezoneDto,
  TimezoneRequestDto,
  ValidationResultDto,
} from './location-models';

/**
 * Client REST de MS1 (location-service) via la Gateway.
 * Routes publiques : /cities, /cities/{cityId}, /cities/by-ville/{villeId}, /cities/nearby.
 * Routes authentifiées : /cities/{cityId}/restrictions (USER/ADMIN).
 * Routes admin : /admin/cities, /admin/countries, /admin/timezones (ADMIN).
 */
@Injectable({ providedIn: 'root' })
export class LocationApi {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = API_BASE_URL;
  private readonly revision = inject(LocationCatalogRevision);

  // --- Catalogue public ---

  searchCities(name: string): Observable<CityDto[]> {
    return this.request(this.http.get<CityDto[]>(`${this.baseUrl}/cities`, {
      params: new HttpParams().set('name', name),
    }));
  }

  geocode(name: string, count = 5): Observable<GeocodingResultDto[]> {
    return this.request(this.http.get<GeocodingResultDto[]>(`${this.baseUrl}/cities/geocode`, {
      params: new HttpParams().set('name', name).set('count', count),
    }));
  }

  getCity(cityId: number): Observable<CityDto> {
    return this.request(this.http.get<CityDto>(`${this.baseUrl}/cities/${cityId}`));
  }

  getCityByVilleId(villeId: string): Observable<CityDto> {
    return this.request(this.http.get<CityDto>(`${this.baseUrl}/cities/by-ville/${encodeURIComponent(villeId)}`));
  }

  getNearby(latitude: number, longitude: number, radiusKm: number): Observable<NearbyCityDto[]> {
    return this.request(this.http.get<NearbyCityDto[]>(`${this.baseUrl}/cities/nearby`, {
      params: new HttpParams()
        .set('latitude', latitude)
        .set('longitude', longitude)
        .set('radius', radiusKm),
    }));
  }

  // --- Enrichissement MS2 (OpenFeign côté MS1) ---

  getActiveRestrictions(cityId: number): Observable<RestrictionDto[]> {
    return this.request(this.http.get<RestrictionDto[]>(`${this.baseUrl}/cities/${cityId}/restrictions`));
  }

  // --- Admin villes ---

  listCities(name?: string, page = 0, size = 100): Observable<LocationPage<CityDto>> {
    let params = new HttpParams().set('page', page).set('size', size).set('sort', 'name');
    if (name?.trim()) params = params.set('name', name.trim());
    return this.request(this.http.get<LocationPage<CityDto>>(`${this.baseUrl}/admin/cities`, { params }));
  }

  getCityAdmin(cityId: number): Observable<CityDto> {
    return this.request(this.http.get<CityDto>(`${this.baseUrl}/admin/cities/${cityId}`));
  }

  createCity(request: CityRequestDto): Observable<CityDto> {
    return this.mutate(this.http.post<CityDto>(`${this.baseUrl}/admin/cities`, request));
  }

  updateCity(cityId: number, request: CityRequestDto): Observable<CityDto> {
    return this.mutate(this.http.put<CityDto>(`${this.baseUrl}/admin/cities/${cityId}`, request));
  }

  deleteCity(cityId: number): Observable<void> {
    return this.mutate(this.http.delete<void>(`${this.baseUrl}/admin/cities/${cityId}`));
  }

  validateCities(requests: readonly CityValidationRequestDto[]): Observable<ValidationResultDto[]> {
    return this.request(this.http.post<ValidationResultDto[]>(`${this.baseUrl}/admin/cities/validate`, requests));
  }

  detectDuplicates(request: DuplicateDetectionRequestDto = {}): Observable<DuplicateGroupDto[]> {
    return this.request(this.http.post<DuplicateGroupDto[]>(
      `${this.baseUrl}/admin/cities/detect-duplicates`, request));
  }

  // --- Admin pays ---

  listCountries(): Observable<CountryDto[]> {
    return this.request(this.http.get<CountryDto[]>(`${this.baseUrl}/admin/countries`));
  }

  getCountry(countryId: number): Observable<CountryDto> {
    return this.request(this.http.get<CountryDto>(`${this.baseUrl}/admin/countries/${countryId}`));
  }

  createCountry(request: CountryRequestDto): Observable<CountryDto> {
    return this.mutate(this.http.post<CountryDto>(`${this.baseUrl}/admin/countries`, request));
  }

  updateCountry(countryId: number, request: CountryRequestDto): Observable<CountryDto> {
    return this.mutate(this.http.put<CountryDto>(`${this.baseUrl}/admin/countries/${countryId}`, request));
  }

  deleteCountry(countryId: number): Observable<void> {
    return this.mutate(this.http.delete<void>(`${this.baseUrl}/admin/countries/${countryId}`));
  }

  // --- Admin fuseaux horaires ---

  listTimezones(): Observable<TimezoneDto[]> {
    return this.request(this.http.get<TimezoneDto[]>(`${this.baseUrl}/admin/timezones`));
  }

  getTimezone(timezoneId: number): Observable<TimezoneDto> {
    return this.request(this.http.get<TimezoneDto>(`${this.baseUrl}/admin/timezones/${timezoneId}`));
  }

  createTimezone(request: TimezoneRequestDto): Observable<TimezoneDto> {
    return this.mutate(this.http.post<TimezoneDto>(`${this.baseUrl}/admin/timezones`, request));
  }

  updateTimezone(timezoneId: number, request: TimezoneRequestDto): Observable<TimezoneDto> {
    return this.mutate(this.http.put<TimezoneDto>(`${this.baseUrl}/admin/timezones/${timezoneId}`, request));
  }

  deleteTimezone(timezoneId: number): Observable<void> {
    return this.mutate(this.http.delete<void>(`${this.baseUrl}/admin/timezones/${timezoneId}`));
  }

  private request<T>(request: Observable<T>): Observable<T> {
    return request.pipe(catchError((error: HttpErrorResponse) => throwError(() => toApiError(error))));
  }

  /** Une mutation admin réussie invalide les données dérivées (ville active, tableaux). */
  private mutate<T>(request: Observable<T>): Observable<T> {
    return this.request(request).pipe(tap(() => this.revision.bump()));
  }
}
