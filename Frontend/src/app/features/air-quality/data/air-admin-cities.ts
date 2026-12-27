import { inject, Injectable } from '@angular/core';
import { EMPTY, expand, map, Observable, reduce } from 'rxjs';
import { LocationApi } from '../../locations/data/location-api';
import type { CityDto } from '../../locations/data/location-models';
import type { City } from '../../locations/location';

@Injectable({ providedIn: 'root' })
export class AirAdminCities {
  private readonly locationApi = inject(LocationApi);

  list(): Observable<readonly City[]> {
    return this.locationApi.listCities(undefined, 0, 100).pipe(
      expand((page) => {
        const nextPage = page.page + 1;

        return nextPage < page.totalPages
          ? this.locationApi.listCities(undefined, nextPage, 100)
          : EMPTY;
      }),
      reduce(
        (all: CityDto[], page) => [...all, ...page.content],
        [] as CityDto[],
      ),
      map((rows) => rows.map((row) => ({
        id: String(row.id),
        name: row.name,
        country: row.country,
        latitude: row.latitude,
        longitude: row.longitude,
        timezone: row.timezone,
      }))),
    );
  }
}