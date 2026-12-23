import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { firstValueFrom } from 'rxjs';
import { describe, expect, it } from 'vitest';
import { LocationApi } from './location-api';
import { ApiCityCatalog } from './api-city-catalog';
import { LocationCatalogRevision } from './location-config';

const city = {
  id: 4,
  villeId: 'sfax',
  name: 'Sfax',
  latitude: 34.7406,
  longitude: 10.7603,
  countryId: 1,
  countryCode: 'TN',
  country: 'Tunisie',
  timezoneId: 1,
  timezone: 'Africa/Tunis',
  openMeteoId: null,
};

describe('Intégration MS1 (location-service)', () => {
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('recherche les villes via GET /cities?name= et mappe CityResponse vers City', async () => {
    const catalog = TestBed.inject(ApiCityCatalog);
    const result = firstValueFrom(catalog.search('sfax'));

    const request = http.expectOne((req) => req.url === 'http://localhost:8085/cities'
      && req.params.get('name') === 'sfax');
    expect(request.request.method).toBe('GET');
    request.flush([city]);

    expect((await result).map((row) => row.id)).toEqual(['4']);
    const found = firstValueFrom(catalog.find('4'));
    http.expectOne('http://localhost:8085/cities/4').flush(city);
    expect(await found).toMatchObject({
      id: '4', name: 'Sfax', country: 'Tunisie', timezone: 'Africa/Tunis',
    });
  });

  it('respecte le minimum de 2 caractères de MS1 et réutilise le cache pour une requête vide', async () => {
    const catalog = TestBed.inject(ApiCityCatalog);

    expect(await firstValueFrom(catalog.search('s'))).toEqual([]);
    http.expectNone(() => true);

    const found = firstValueFrom(catalog.find('4'));
    http.expectOne('http://localhost:8085/cities/4').flush(city);
    expect((await found)?.name).toBe('Sfax');

    expect((await firstValueFrom(catalog.search(''))).map((row) => row.name)).toEqual(['Sfax']);
  });

  it('résout un slug legacy via GET /cities/by-ville/{villeId} et renvoie undefined sur 404', async () => {
    const catalog = TestBed.inject(ApiCityCatalog);

    const bySlug = firstValueFrom(catalog.find('sfax'));
    http.expectOne('http://localhost:8085/cities/by-ville/sfax').flush(city);
    expect((await bySlug)?.id).toBe('4');

    const missing = firstValueFrom(catalog.find('999'));
    http.expectOne('http://localhost:8085/cities/999').flush(
      { status: 404, detail: 'City not found: 999' },
      { status: 404, statusText: 'Not Found' },
    );
    expect(await missing).toBeUndefined();
  });

  it('calcule les villes proches via GET /cities/nearby et exclut la ville courante', async () => {
    const catalog = TestBed.inject(ApiCityCatalog);
    const result = firstValueFrom(catalog.nearby({ latitude: 34.7406, longitude: 10.7603 }, 50, '4'));

    const request = http.expectOne((req) => req.url === 'http://localhost:8085/cities/nearby');
    expect(request.request.params.get('latitude')).toBe('34.7406');
    expect(request.request.params.get('longitude')).toBe('10.7603');
    expect(request.request.params.get('radius')).toBe('50');
    request.flush([
      { city, distanceKm: 0 },
      { city: { ...city, id: 1, villeId: 'tunis', name: 'Tunis' }, distanceKm: 270.2 },
    ]);

    expect((await result).map((entry) => entry.city.name)).toEqual(['Tunis']);
  });

  it('appelle les routes admin et expose les messages ProblemDetail', async () => {
    const api = TestBed.inject(LocationApi);
    const revision = TestBed.inject(LocationCatalogRevision);
    const before = revision.changes();

    const created = firstValueFrom(api.createCity({
      name: 'Berlin', latitude: 52.52, longitude: 13.4, countryId: 2, timezoneId: 2,
    }));
    const request = http.expectOne('http://localhost:8085/admin/cities');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toMatchObject({ name: 'Berlin', countryId: 2 });
    request.flush({ ...city, id: 10, villeId: 'berlin', name: 'Berlin' });
    await created;
    expect(revision.changes()).toBe(before + 1);

    const conflict = firstValueFrom(api.createCountry({ name: 'Tunisie', isoCode: 'TN' }));
    http.expectOne('http://localhost:8085/admin/countries').flush(
      { detail: "Un pays nommé 'Tunisie' existe déjà" },
      { status: 409, statusText: 'Conflict' },
    );
    await expect(conflict).rejects.toMatchObject({
      status: 409,
      message: "Un pays nommé 'Tunisie' existe déjà",
    });
  });

  it('charge les restrictions actives de la ville via MS1', async () => {
    const api = TestBed.inject(LocationApi);
    const result = firstValueFrom(api.getActiveRestrictions(4));
    http.expectOne('http://localhost:8085/cities/4/restrictions').flush([
      { id: 1, villeId: '4', dateDebut: '2026-12-01', dateFin: '2026-12-31', motif: 'Sécheresse', statut: 'ACTIVE' },
    ]);
    expect((await result)[0]).toMatchObject({ motif: 'Sécheresse', statut: 'ACTIVE' });
  });
});
