import { inject, Injectable } from '@angular/core';
import { map, Observable } from 'rxjs';
import { City } from '../../locations/location';
import { ForecastApi, TypeActivite } from '../data/forecast-api';
import { ActivitiesData, Activity } from './activities';

// Map frontend display label to backend TypeActivite enum
const typeMap: Record<string, TypeActivite> = {
  'Randonnée': 'RANDONNEE',
  'Course': 'COURSE',
  'Vélo': 'VELO',
  'Pique-nique': 'PIQUE_NIQUE',
};

// Map backend verdict to French display label
const verdictLabel: Record<string, string> = {
  'FAVORABLE': 'Favorable',
  'A_SURVEILLER': 'À surveiller',
  'DEFAVORABLE': 'Défavorable',
  'INDETERMINE': 'Indéterminé',
};

/** Activités planifiées lues et enregistrées dans MS3 (mode Keycloak). */
@Injectable({ providedIn: 'root' })
export class RemoteActivitiesData extends ActivitiesData {
  private readonly api = inject(ForecastApi);

  override list(): Observable<Activity[]> {
    return this.api.getMesActivites().pipe(
      map((items) =>
        items.map((a) => ({
          id: a.id,
          owner: '',                           // auteurId not exposed by backend
          cityId: a.villeId,
          cityName: a.villeId,                 // city name not in response; use id as fallback
          date: a.dateActivite,
          timezone: 'UTC',
          type: a.typeActivite,
          title: a.titre,
          comment: a.commentaire ?? '',
          verdict: verdictLabel[a.verdict] ?? a.verdict,
        })),
      ),
    );
  }

  override save(city: City, date: string, type: string, title: string, comment: string, id?: string): Observable<unknown> {
    const backendType = typeMap[type] ?? (type.toUpperCase() as TypeActivite);
    const request = {
      villeId: city.id,
      titre: title.trim(),
      typeActivite: backendType,
      dateActivite: date,
      commentaire: comment.trim() || undefined,
    };
    return id ? this.api.modifierActivite(id, request) : this.api.creerActivite(request);
  }

  override remove(id: string): Observable<unknown> {
    return this.api.supprimerActivite(id);
  }
}
