import { Component, computed, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed, toObservable } from '@angular/core/rxjs-interop';
import { catchError, map, of, startWith, switchMap } from 'rxjs';
import { CatalogAdmin } from '../locations/data/catalog-admin';
import { CatalogStore } from '../locations/data/city-catalog';
import { LocationApi } from '../locations/data/location-api';
import { LOCATIONS_BACKEND, LocationCatalogRevision } from '../locations/data/location-config';
import type { CityDto, CountryDto, TimezoneDto } from '../locations/data/location-models';
import { AdminTable, AdminTableConfig, columns, removeAction } from './admin-table';

@Component({
  imports: [AdminTable],
  template: `
    <h1 class="page-title">Catalogue géographique</h1>
    <div class="section-stack">
      <label>Filtrer le catalogue <input #filter type="search" class="field" (input)="query.set(filter.value)" /></label>
      <app-admin-table [config]="cities()" />
      <div class="chart-grid account-layout">
        <app-admin-table [config]="countries()" />
        <app-admin-table [config]="zones()" />
      </div>
    </div>
  `,
})
export class CataloguePage {
  private readonly backend = inject(LOCATIONS_BACKEND);
  private readonly mockApi = inject(CatalogAdmin);
  private readonly store = inject(CatalogStore);
  private readonly api = inject(LocationApi);
  private readonly revision = inject(LocationCatalogRevision);
  private readonly apiCountries = signal<readonly CountryDto[]>([]);
  private readonly apiZones = signal<readonly TimezoneDto[]>([]);
  protected readonly query = signal('');

  constructor() {
    if (this.backend === 'api') {
      const destroyRef = inject(DestroyRef);
      const refresh = toObservable(this.revision.changes).pipe(startWith(0));
      refresh.pipe(
        switchMap(() => this.api.listCountries().pipe(catchError(() => of([] as CountryDto[])))),
        takeUntilDestroyed(destroyRef),
      ).subscribe((rows) => this.apiCountries.set(rows));
      refresh.pipe(
        switchMap(() => this.api.listTimezones().pipe(catchError(() => of([] as TimezoneDto[])))),
        takeUntilDestroyed(destroyRef),
      ).subscribe((rows) => this.apiZones.set(rows));
    }
  }

  protected readonly cities = computed<AdminTableConfig>(() => {
    this.query();
    this.revision.changes();
    return this.backend === 'api' ? this.apiCities() : this.mockCities();
  });

  protected readonly countries = computed<AdminTableConfig>(() => {
    this.query();
    this.revision.changes();
    return this.backend === 'api' ? this.apiCountriesConfig() : this.mockReference('countries');
  });

  protected readonly zones = computed<AdminTableConfig>(() => {
    this.query();
    this.revision.changes();
    return this.backend === 'api' ? this.apiZonesConfig() : this.mockReference('zones');
  });

  // --- Backend MS1 (LocationApi) ---

  private apiCities(): AdminTableConfig {
    const countryOptions = this.apiCountries().map((row) => ({ value: String(row.id), label: row.name }));
    const zoneOptions = this.apiZones().map((row) => ({ value: String(row.id), label: row.ianaName }));
    return {
      title: 'Villes',
      createLabel: 'Ajouter une ville',
      editLabel: 'Modifier la ville',
      columns: columns(['name', 'Ville'], ['country', 'Pays'], ['timezone', 'Fuseau'], ['latitude', 'Latitude'], ['longitude', 'Longitude']),
      fields: [
        { key: 'name', label: 'Nom' },
        { key: 'villeId', label: 'Identifiant (slug)', optional: true, readonlyOnEdit: true },
        { key: 'countryId', label: 'Pays', choices: countryOptions },
        { key: 'timezoneId', label: 'Fuseau', choices: zoneOptions },
        { key: 'latitude', label: 'Latitude', type: 'number', step: 'any' },
        { key: 'longitude', label: 'Longitude', type: 'number', step: 'any' },
      ],
      load: () => this.api.listCities(undefined, 0, 200).pipe(map((page) => page.content
        .filter((row) => this.matches(row.name, row.country, row.timezone))
        .map((row) => this.cityRow(row)))),
      save: (values, row) => {
        const request = {
          name: values['name'].trim(),
          latitude: Number(values['latitude']),
          longitude: Number(values['longitude']),
          countryId: Number(values['countryId']),
          timezoneId: Number(values['timezoneId']),
        };
        const villeId = values['villeId']?.trim();
        if (!row && villeId) return this.api.createCity({ ...request, villeId });
        return row ? this.api.updateCity(Number(row.id), request) : this.api.createCity(request);
      },
      actions: [removeAction('la ville', (row) => this.api.deleteCity(Number(row.id)))],
    };
  }

  private apiCountriesConfig(): AdminTableConfig {
    return {
      title: 'Pays',
      createLabel: 'Ajouter un pays',
      editLabel: 'Modifier le pays',
      columns: columns(['isoCode', 'Code'], ['name', 'Nom']),
      fields: [
        { key: 'isoCode', label: 'Code pays (2 lettres)' },
        { key: 'name', label: 'Nom du pays' },
      ],
      load: () => this.api.listCountries().pipe(map((rows) => rows
        .filter((row) => this.matches(row.isoCode ?? '', row.name))
        .map((row) => ({ id: String(row.id), label: row.name, cells: { isoCode: row.isoCode ?? '', name: row.name } })))),
      save: (values, row) => {
        const request = { name: values['name'].trim(), isoCode: values['isoCode'].trim() };
        return row ? this.api.updateCountry(Number(row.id), request) : this.api.createCountry(request);
      },
      actions: [removeAction('le pays', (row) => this.api.deleteCountry(Number(row.id)))],
    };
  }

  private apiZonesConfig(): AdminTableConfig {
    return {
      title: 'Fuseaux horaires',
      createLabel: 'Ajouter un fuseau',
      editLabel: 'Modifier le fuseau',
      columns: columns(['name', 'Nom'], ['ianaName', 'Fuseau IANA']),
      fields: [
        { key: 'name', label: 'Nom' },
        { key: 'ianaName', label: 'Fuseau IANA' },
      ],
      load: () => this.api.listTimezones().pipe(map((rows) => rows
        .filter((row) => this.matches(row.name, row.ianaName))
        .map((row) => ({ id: String(row.id), label: row.name, cells: { name: row.name, ianaName: row.ianaName } })))),
      save: (values, row) => {
        const request = { name: values['name'].trim(), ianaName: values['ianaName'].trim() };
        return row ? this.api.updateTimezone(Number(row.id), request) : this.api.createTimezone(request);
      },
      actions: [removeAction('le fuseau', (row) => this.api.deleteTimezone(Number(row.id)))],
    };
  }

  private cityRow(row: CityDto) {
    return {
      id: String(row.id),
      label: row.name,
      cells: {
        name: row.name,
        villeId: row.villeId,
        countryId: String(row.countryId),
        timezoneId: String(row.timezoneId),
        country: row.country,
        timezone: row.timezone,
        latitude: row.latitude,
        longitude: row.longitude,
      },
    };
  }

  // --- Backend démo local (CatalogAdmin) ---

  private mockCities(): AdminTableConfig {
    return {
      title: 'Villes', createLabel: 'Ajouter une ville', editLabel: 'Modifier la ville',
      columns: columns(['name', 'Ville'], ['countryCode', 'Pays'], ['timezone', 'Fuseau'], ['latitude', 'Latitude'], ['longitude', 'Longitude']),
      fields: [
        { key: 'name', label: 'Nom' },
        { key: 'countryCode', label: 'Pays', choices: this.store.countries.rows().map((row) => ({ value: row.id, label: row.name })) },
        { key: 'zoneId', label: 'Fuseau', choices: this.store.zones.rows().map((row) => ({ value: row.id, label: row.name })) },
        { key: 'latitude', label: 'Latitude', type: 'number', step: 'any' },
        { key: 'longitude', label: 'Longitude', type: 'number', step: 'any' },
      ],
      load: () => this.mockApi.cities().pipe(map((rows) => rows.filter((row) => this.matches(row.name, row.countryCode)).map((row) => ({
        id: row.id, label: row.name, cells: { ...row, timezone: this.store.zones.rows().find((zone) => zone.id === row.zoneId)?.name },
      })))),
      save: (values, row) => this.mockApi.saveCity({
        name: values['name'], countryCode: values['countryCode'], zoneId: values['zoneId'],
        latitude: Number(values['latitude']), longitude: Number(values['longitude']),
      }, row?.id),
      actions: [removeAction('la ville', (row) => this.mockApi.removeCity(row.id))],
    };
  }

  private mockReference(kind: 'countries' | 'zones'): AdminTableConfig {
    const countries = kind === 'countries';
    return {
      title: countries ? 'Pays' : 'Fuseaux horaires',
      createLabel: countries ? 'Ajouter un pays' : 'Ajouter un fuseau',
      editLabel: countries ? 'Modifier le pays' : 'Modifier le fuseau',
      columns: columns(['id', countries ? 'Code' : 'Identifiant'], ['name', 'Nom']),
      fields: [{ key: 'id', label: countries ? 'Code pays' : 'Identifiant', readonlyOnEdit: true },
        { key: 'name', label: countries ? 'Nom du pays' : 'Fuseau IANA' }],
      load: () => (countries ? this.mockApi.countries() : this.mockApi.zones()).pipe(map((rows) =>
        rows.filter((row) => this.matches(row.id, row.name)).map((row) => ({ id: row.id, label: row.name, cells: { ...row } })),
      )),
      save: (values, row) => this.mockApi.saveReference(kind, row?.id ?? values['id'], values['name'], !row),
      actions: [removeAction(countries ? 'le pays' : 'le fuseau', (row) => this.mockApi.removeReference(kind, row.id))],
    };
  }

  private matches(...values: string[]): boolean {
    return values.some((value) => value.toLocaleLowerCase('fr').includes(this.query().trim().toLocaleLowerCase('fr')));
  }
}
