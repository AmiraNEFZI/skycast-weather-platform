import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { ApiError } from '../../../core/auth/api-error';
import { API_BASE_URL } from '../../../core/config/api-config';
import { HistoryApi } from './history-api';
import type { ObservationRequest } from './history-models';

describe('HistoryApi', () => {
  let api: HistoryApi;
  let http: HttpTestingController;
  const baseUrl = `${API_BASE_URL}/api/history`;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    api = TestBed.inject(HistoryApi);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('loads statistics for a city and period', () => {
    let result: unknown;
    api.getStats('6', '2024-01-01', '2024-12-31').subscribe((value) => result = value);
    const request = http.expectOne(`${baseUrl}/cities/6/stats?from=2024-01-01&to=2024-12-31`);
    expect(request.request.method).toBe('GET');
    request.flush({ nbObservations: 12 });
    expect(result).toEqual({ nbObservations: 12 });
  });

  it('requests aggregated evolution with the chosen granularity', () => {
    api.getEvolution('6', '2024-01-01', '2024-12-31', 'WEEK').subscribe();
    const request = http.expectOne(
      `${baseUrl}/cities/6/evolution?from=2024-01-01&to=2024-12-31&granularite=WEEK`,
    );
    expect(request.request.method).toBe('GET');
    request.flush({ serie: [] });
  });

  it('filters and paginates observations', () => {
    api.getObservations('6', '2024-01-01', '2024-12-31', 2, 25).subscribe();
    const request = http.expectOne(
      `${baseUrl}/observations?villeId=6&from=2024-01-01&to=2024-12-31&page=2&size=25`,
    );
    expect(request.request.method).toBe('GET');
    request.flush({ content: [], totalElements: 0, totalPages: 0, number: 2, size: 25, first: false, last: true });
  });

  it('creates, updates and deletes observations', () => {
    const body: ObservationRequest = {
      villeId: '6', villeNom: 'Sfax', dateObservation: '2024-12-25',
      tempMin: 8.5, tempMax: 18.2, tempMoy: 13.4,
      precipitationMm: 0, ventMaxKmh: 25.3, humiditePct: 65, source: 'MANUEL',
    };
    api.createObservation(body).subscribe();
    const create = http.expectOne(`${baseUrl}/observations`);
    expect(create.request.method).toBe('POST');
    expect(create.request.body).toEqual(body);
    create.flush({ id: 10 });

    api.updateObservation(10, body).subscribe();
    const update = http.expectOne(`${baseUrl}/observations/10`);
    expect(update.request.method).toBe('PUT');
    expect(update.request.body).toEqual(body);
    update.flush({ id: 10 });

    api.deleteObservation(10).subscribe();
    const remove = http.expectOne(`${baseUrl}/observations/10`);
    expect(remove.request.method).toBe('DELETE');
    remove.flush(null);
  });

  it('deletes every observation of a city with the query parameter', () => {
    api.deleteCityObservations('6').subscribe();
    const request = http.expectOne(`${baseUrl}/observations?villeId=6`);
    expect(request.request.method).toBe('DELETE');
    request.flush({ villeId: '6', nbSupprimees: 12 });
  });

  it('loads climate normals, records, indicators and current comparison', () => {
    api.getClimateNormals('6', '2020-01-01', '2024-12-31').subscribe();
    http.expectOne(`${baseUrl}/cities/6/climate-normals?from=2020-01-01&to=2024-12-31`).flush({ mois: [] });

    api.getRecords('6').subscribe();
    http.expectOne(`${baseUrl}/cities/6/records`).flush({});

    api.getIndicators('6', '2024-01-01', '2024-12-31').subscribe();
    http.expectOne(`${baseUrl}/cities/6/indicators?from=2024-01-01&to=2024-12-31`).flush({});

    api.getVsCurrent('6').subscribe();
    const current = http.expectOne(`${baseUrl}/cities/6/vs-current`);
    expect(current.request.method).toBe('GET');
    current.flush({});
  });

  it('compares two periods with all four bounds', () => {
    api.comparePeriods('6', '2023-01-01', '2023-12-31', '2024-01-01', '2024-12-31').subscribe();
    const request = http.expectOne(
      `${baseUrl}/cities/6/compare?periodAFrom=2023-01-01&periodATo=2023-12-31`
      + '&periodBFrom=2024-01-01&periodBTo=2024-12-31',
    );
    expect(request.request.method).toBe('GET');
    request.flush({});
  });

  it('exports history as a CSV blob', () => {
    let result: Blob | undefined;
    api.exportCsv('6', '2024-01-01', '2024-12-31').subscribe((value) => result = value);
    const request = http.expectOne(`${baseUrl}/cities/6/export.csv?from=2024-01-01&to=2024-12-31`);
    expect(request.request.method).toBe('GET');
    expect(request.request.responseType).toBe('blob');
    const blob = new Blob(['date_observation'], { type: 'text/csv' });
    request.flush(blob);
    expect(result).toBe(blob);
  });

  it('imports Open-Meteo history and reads the import log', () => {
    api.importHistorical({ villeId: '6', dateDebut: '2024-01-01', dateFin: '2024-01-31' }).subscribe();
    const importRequest = http.expectOne(`${baseUrl}/import`);
    expect(importRequest.request.method).toBe('POST');
    expect(importRequest.request.body).toEqual({ villeId: '6', dateDebut: '2024-01-01', dateFin: '2024-01-31' });
    importRequest.flush({ importLogId: 1, nbLignesImportees: 31 });

    api.getImports('6', 'SUCCESS', 0, 10).subscribe();
    const logs = http.expectOne(`${baseUrl}/imports?villeId=6&statut=SUCCESS&page=0&size=10`);
    expect(logs.request.method).toBe('GET');
    logs.flush({ content: [], totalElements: 0, totalPages: 0, number: 0, size: 10, first: true, last: true });
  });

  it('captures the current MS3 weather for a city', () => {
    api.syncCurrent('6').subscribe();
    const request = http.expectOne(`${baseUrl}/cities/6/sync-current`);
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({});
    request.flush({ id: 1, dateObservation: '2026-12-28', source: 'MS3' });
  });

  it('turns backend conflict details into a readable ApiError', () => {
    let error: unknown;
    api.createObservation({
      villeId: '6', villeNom: 'Sfax', dateObservation: '2024-12-25',
      tempMin: null, tempMax: null, tempMoy: null,
      precipitationMm: null, ventMaxKmh: null, humiditePct: null, source: 'MANUEL',
    }).subscribe({ error: (value) => error = value });
    const request = http.expectOne(`${baseUrl}/observations`);
    request.flush({ detail: 'Une observation existe déjà pour cette ville et cette date' }, {
      status: 409,
      statusText: 'Conflict',
    });
    expect(error).toBeInstanceOf(ApiError);
    expect((error as ApiError).status).toBe(409);
    expect((error as ApiError).message).toContain('existe déjà');
  });
});
