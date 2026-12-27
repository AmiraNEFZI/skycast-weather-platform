import { Component, computed, inject, signal } from '@angular/core';
import { map, throwError } from 'rxjs';

import { AUTH_MODE } from '../../core/config/api-config';
import { DEMO_NOW } from '../../core/config/demo-clock';
import { AdminMock } from '../../core/session/admin-mock';

import { FormAction } from '../../shared/ui/form-action';

import {
  AirData,
  airMetrics,
  AirReading,
} from '../air-quality/data/air-quality';

import {
  AirAdminRequest,
  AirQualityApi,
} from '../air-quality/data/air-quality-api';

import { AirAdminCities } from '../air-quality/data/air-admin-cities';

import { CatalogStore } from '../locations/data/city-catalog';
import type { City } from '../locations/location';

import { AdminCityFilter } from './admin-city-filter';
import {
  AdminTable,
  AdminTableConfig,
  columns,
  removeAction,
} from './admin-table';

@Component({
  imports: [AdminCityFilter, AdminTable],
  template: `
    <h1 class="page-title">Mesures air et UV</h1>

    <div class="section-stack">
      <div class="heading-row">

        @if (isDemo) {
          <app-admin-city-filter [(value)]="cityId" />
        } @else {
          <label>
            Ville

            <select
              #citySelect
              class="field"
              (change)="cityId.set(citySelect.value)"
            >
              <option value="" [selected]="!cityId()">
                Choisir une ville
              </option>

              @for (item of apiCities(); track item.id) {
                <option
                  [value]="item.id"
                  [selected]="cityId() === item.id"
                >
                  {{ item.name }} — {{ item.country }}
                </option>
              }
            </select>
          </label>
        }

        @if (city(); as selected) {
          <button
            class="button button-secondary"
            type="button"
            [disabled]="sync.busy()"
            (click)="synchroniser(selected)"
          >
            Synchroniser {{ selected.name }}
          </button>
        }
      </div>

      @if (citiesError()) {
        <p role="alert" class="error-text">{{ citiesError() }}</p>
      }

      @if (sync.done()) {
        <p role="status">Synchronisation terminée.</p>
      }

      @if (sync.error()) {
        <p role="alert" class="error-text">{{ sync.error() }}</p>
      }

      @if (table(); as view) {
        <app-admin-table [config]="view" />
      }
    </div>
  `,
})
export class AirAdminPage {

  protected readonly isDemo = AUTH_MODE === 'demo';

  private readonly demoData = inject(AirData);
  private readonly api = inject(AirQualityApi);
  private readonly citiesApi = inject(AirAdminCities);
  private readonly catalog = inject(CatalogStore);
  private readonly admin = inject(AdminMock);

  protected readonly sync = new FormAction();
  protected readonly apiCities = signal<readonly City[]>([]);
  protected readonly citiesError = signal('');

  protected readonly cityId = signal('1');

  private readonly initialTime = this.isDemo
    ? inject(DEMO_NOW).toISOString().slice(0, 19)
    : new Date().toISOString().slice(0, 19);

  protected readonly city = computed(() => {
    const cities = this.isDemo
      ? this.catalog.publicCities()
      : this.apiCities();

    return cities.find((item) => item.id === this.cityId());
  });

  constructor() {
    if (!this.isDemo) {
      this.citiesApi.list().subscribe({
        next: (cities) => {
          this.apiCities.set(cities);

          // Conserver l'ID initial s'il existe, sinon choisir
          // la première ville disponible.
          if (!cities.some((item) => item.id === this.cityId())) {
            this.cityId.set(cities[0]?.id ?? '');
          }
        },
        error: () => {
          this.citiesError.set(
            'Impossible de charger les villes depuis MS1.'
          );
        },
      });
    }
  }

  protected synchroniser(city: City): void {
  const request = this.isDemo
    ? this.demoData.sync(city.id)
    : this.api.sync(city.id).pipe(map(() => undefined));

  this.sync.run(request, () => this.admin.refresh());
}

  protected readonly table = computed<AdminTableConfig | undefined>(() => {
    const city = this.city();

    if (!city) {
      return undefined;
    }

    return {
      title: `Relevés sur 7 jours · ${city.name}`,
      createLabel: 'Saisir un relevé',
      editLabel: 'Corriger le relevé',

      columns: columns(
        ['timestamp', 'Horodatage UTC'],
        ...airMetrics.map(({ key, title, unit }) =>
          [key, unit ? `${title} (${unit})` : title] as [string, string]
        ),
        ['source', 'Source'],
      ),

      fields: [
        {
          key: 'time',
          label: 'Date et heure UTC',
          type: 'datetime-local',
          step: '1',
          initial: this.initialTime,
          readonlyOnEdit: !this.isDemo,
        },

        ...airMetrics.map(({ key, title, unit }) => ({
          key,
          label: unit ? `${title} (${unit})` : title,
          type: 'number' as const,
          step: key === 'aqi' ? '1' : 'any',
          optional: this.isDemo,
        })),
      ],

      load: () => {
        if (this.isDemo) {
          return this.demoData.adminRows(city.id).pipe(
            map((rows) => rows.map((row) => ({
              id: row.timestamp,
              cells: {
                ...row.values,
                timestamp: row.timestamp,
                time: row.timestamp.slice(0, 19),
                source: row.source,
              },
            }))),
          );
        }

        return this.api.adminReadings(city.id).pipe(
          map((rows) => [...rows]
            .sort((a, b) => b.timestamp.localeCompare(a.timestamp))
            .map((row) => ({
              id: row.timestamp,
              cells: {
                timestamp: row.timestamp,
                time: row.timestamp.slice(0, 19),
                aqi: row.usAqi,
                pm25: row.pm25,
                pm10: row.pm10,
                uv: row.uvIndex,
                source: row.source ?? 'Inconnue',
              },
            }))),
        );
      },

      save: (fields, row) => {
        const values = Object.fromEntries(
          airMetrics.map(({ key }) => [
            key,
            fields[key] === '' || fields[key] == null
              ? null
              : Number(fields[key]),
          ]),
        ) as AirReading['values'];

        if (this.isDemo) {
          return this.demoData.save(
            city.id,
            fields['time'] + 'Z',
            values,
            row?.id,
          );
        }

        // MS6 exige les quatre valeurs et un AQI entier.
        const { aqi, pm25, pm10, uv } = values;

        if (
          aqi === null || pm25 === null || pm10 === null || uv === null ||
          !Number.isInteger(aqi) ||
          [aqi, pm25, pm10, uv].some(
            (value) => !Number.isFinite(value) || value < 0
          )
        ) {
          return throwError(() =>
            new Error('Renseignez quatre valeurs positives ou nulles ; l’AQI doit être entier.')
          );
        }

        // Pour une correction, conserver exactement le timestamp d'origine.
        const rawTimestamp = row?.id ?? `${fields['time']}Z`;
const timeMs = Date.parse(rawTimestamp);

if (!Number.isFinite(timeMs)) {
  return throwError(() => new Error('La date UTC est invalide.'));
}

// Pour une modification, conserver l'identifiant exact.
// Pour une création, inclure les secondes au format ISO.
const timestamp = row?.id ?? new Date(timeMs).toISOString();

        const request: AirAdminRequest = {
          villeId: Number(city.id),
          timestamp,
          usAqi: aqi,
          pm25,
          pm10,
          uvIndex: uv,
        };

        return row
          ? this.api.update(city.id, row.id, request)
          : this.api.create(request);
      },

      actions: [
        removeAction(
          `le relevé de ${city.name} du`,
          (row) => this.isDemo
            ? this.demoData.remove(city.id, row.id)
            : this.api.remove(city.id, row.id),
        ),
      ],
    };
  });
}