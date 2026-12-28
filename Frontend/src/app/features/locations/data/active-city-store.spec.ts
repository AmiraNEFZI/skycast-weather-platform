import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { of } from 'rxjs';
import { describe, expect, it } from 'vitest';
import { City } from '../location';
import { ActiveCityStore } from './active-city-store';
import { CITY_CATALOG, CityCatalog } from './city-catalog';

const cities: readonly City[] = [
  { id: '2', name: 'Sousse', country: 'Tunisie', latitude: 35.8256, longitude: 10.6084, timezone: 'Africa/Tunis' },
  { id: '6', name: 'Sfax', country: 'Tunisie', latitude: 34.7406, longitude: 10.7603, timezone: 'Africa/Tunis' },
];

function createCatalog(available: readonly City[]): CityCatalog {
  return {
    search: () => of(available),
    find: (id) => of(available.find((city) => city.id === id)),
    nearby: () => of([]),
  };
}

async function settle(): Promise<void> {
  await Promise.resolve();
  await Promise.resolve();
}

describe('ActiveCityStore', () => {
  async function setup(available: readonly City[], url = '/') {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        { provide: CITY_CATALOG, useValue: createCatalog(available) },
      ],
    });
    await TestBed.inject(Router).navigateByUrl(url);
    const store = TestBed.inject(ActiveCityStore);
    await settle();
    return store;
  }

  it('bascule sur une autre ville quand la ville par défaut a été supprimée', async () => {
    const store = await setup(cities);

    expect(store.state()).toMatchObject({
      status: 'success',
      city: { id: '2', name: 'Sousse' },
      invalidLink: false,
    });
  });

  it('signale un lien invalide quand la ville demandée n existe plus', async () => {
    const store = await setup(cities, '/?ville=1');

    expect(store.state()).toMatchObject({
      status: 'success',
      city: { id: '2', name: 'Sousse' },
      invalidLink: true,
    });
  });

  it('essaie les villes de secours jusqu à en trouver une disponible', async () => {
    const store = await setup(cities.filter((city) => city.id !== '2'));

    expect(store.state()).toMatchObject({
      status: 'success',
      city: { id: '6', name: 'Sfax' },
      invalidLink: false,
    });
  });

  it('reste en erreur seulement si aucune ville du catalogue n est disponible', async () => {
    const store = await setup([]);

    expect(store.state()).toEqual({ status: 'error' });
  });
});
