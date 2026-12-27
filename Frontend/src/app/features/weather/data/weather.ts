import { inject, InjectionToken } from '@angular/core';
import { forkJoin, map, Observable, of, timer, catchError, switchMap } from 'rxjs';
import { DEMO_NOW } from '../../../core/config/demo-clock';
import { DEMO_CONFIG } from '../../../core/config/demo-config';
import { CITY_CATALOG } from '../../locations/data/city-catalog';
import { CityId } from '../../locations/location';
import { ReviewEdits } from './review-edits';
import { WeatherManaged } from './weather-managed';
import { OpenMeteoApi } from './openmeteo-api';
import { ForecastApi, ConditionMeteo } from '../../forecasts/data/forecast-api';

const conditions = {
  ENSOLEILLE: { label: 'Ensoleille', icon: '☀' },
  PARTIELLEMENT_NUAGEUX: { label: 'Partiellement nuageux', icon: '🌤' },
  NUAGEUX: { label: 'Nuageux', icon: '☁' },
  BROUILLARD: { label: 'Brouillard', icon: '🌫' },
  BRUINE: { label: 'Bruine', icon: '🌦' },
  PLUIE: { label: 'Pluie', icon: '☂' },
  NEIGE: { label: 'Neige', icon: '❄' },
  ORAGE: { label: 'Orage', icon: '⛈' },
};
export type Condition = keyof typeof conditions;
export { conditions };

interface ObservationDto {
  locationId: string;
  temperature: number;
  humidity: number | null;
  windSpeed: number | null;
  condition: Condition;
  observedAt: string;
  stale: boolean;
}

export interface Observation {
  cityId: CityId;
  temperatureC: number;
  humidityPercent: number | null;
  windKmh: number | null;
  condition: Condition;
  observedAt: string;
  stale: boolean;
}

interface FeedbackDto {
  id: string;
  auteur: string;
  note: number;
  commentaire: string;
  date: string;
  reponse?: string;
}

export interface Review {
  id: string;
  author: string;
  score: number;
  comment: string;
  date: string;
  reply?: string;
  owner?: string;
}

export type ReviewSort = 'recent' | 'rating';
export interface ReviewPage {
  readonly items: readonly Review[];
  readonly total: number;
}
interface ShowcaseCity {
  readonly id: CityId;
  readonly label: string;
  readonly temperatureC: number | null;
  readonly condition: Condition | undefined;
}

interface WeatherPort {
  current(id: CityId): Observable<Observation | null>;
  showcase(): Observable<readonly ShowcaseCity[]>;
  feedback(id: CityId, page: number, size: number, sort: ReviewSort): Observable<ReviewPage>;
}

const currentWeather: Partial<Record<CityId, Pick<ObservationDto, 'temperature' | 'humidity' | 'windSpeed' | 'condition'>>> = {
  '1': { temperature: 22, humidity: 62, windSpeed: 14, condition: 'ENSOLEILLE' },
  '2': { temperature: 24, humidity: 69, windSpeed: null, condition: 'NUAGEUX' },
  '3': { temperature: 23, humidity: 66, windSpeed: 18, condition: 'NUAGEUX' },
  '4': { temperature: 21, humidity: 64, windSpeed: 19, condition: 'ENSOLEILLE' },
  '5': { temperature: 12, humidity: 82, windSpeed: 21, condition: 'PLUIE' },
  '6': { temperature: 26, humidity: 55, windSpeed: 11, condition: 'ENSOLEILLE' },
  '7': { temperature: 22, humidity: 60, windSpeed: 12, condition: 'ENSOLEILLE' },
};

const tunisReviews = [
  { auteur: 'Amel', note: 4, commentaire: 'Le vent s\'est leve en fin de matinee.' },
  { auteur: 'Karim', note: 5, commentaire: 'Les eclaircies sont arrivees a temps pour ma sortie.', reponse: 'Merci pour ce retour depuis Tunis.' },
  { auteur: 'Nour', note: 3, commentaire: 'Un peu plus frais pres du lac en matinee.' },
  { auteur: 'Sami', note: 4, commentaire: 'Le ciel etait degagee dans le centre.' },
  { auteur: 'Ines', note: 5, commentaire: 'Les temperatures correspondaient a mon releve.' },
];

export const WEATHER = new InjectionToken<WeatherPort>('Donnees meteo et avis', {
  providedIn: 'root',
  factory: () => {
    const delay = inject(DEMO_CONFIG).responseDelayMs;
    const now = inject(DEMO_NOW).getTime();
    const catalogue = inject(CITY_CATALOG);
    const edits = inject(ReviewEdits);
    const managed = inject(WeatherManaged);
    const forecastApi = inject(ForecastApi);

    const mapCondition = (conditionMeteo: string): Condition => {
      const condition = conditionMeteo as ConditionMeteo;
      if (condition in conditions) {
        return condition as Condition;
      }
      return 'ENSOLEILLE'; // Default fallback
    };

    const lastObservation = (id: CityId): ObservationDto | null => {
      const data = currentWeather[id];
      if (!data) return null;
      const stale = id === '2';
      return { ...data, locationId: id, observedAt: new Date(now - (stale ? 6 : 0.25) * 3_600_000).toISOString(), stale };
    };
    return {
      current: (id) => forecastApi.getCurrentWeather(id).pipe(
        map((dto) => ({
          cityId: dto.villeId,
          temperatureC: dto.temperature ?? 0,
          humidityPercent: dto.relativeHumidity,
          windKmh: dto.windSpeed,
          condition: mapCondition(dto.condition),
          observedAt: dto.observationTime,
          stale: false,
        })),
        catchError(() => {
          // Fallback to demo data if API fails
          const demoDto = lastObservation(id);
          return demoDto ? of({
            cityId: demoDto.locationId,
            temperatureC: demoDto.temperature,
            humidityPercent: demoDto.humidity,
            windKmh: demoDto.windSpeed,
            condition: demoDto.condition,
            observedAt: demoDto.observedAt,
            stale: demoDto.stale,
          }) : of(null);
        }),
      ),
      showcase: () => {
        const entries = managed.showcase.rows();
        if (!entries.length) return of([]);
        return forkJoin(entries.map((id) => catalogue.find(id).pipe(map((city) => {
          const observation = lastObservation(id);
          return city && {
            id, label: city.name, temperatureC: observation?.temperature ?? null, condition: observation?.condition,
          };
        })))).pipe(map((items) => items.filter((city) => city !== undefined)));
      },
      feedback: (id, page, size, sort) => timer(delay / 2).pipe(map(() => {
        const seed = id === '1' ? tunisReviews : id === '5'
          ? [{ auteur: 'Camille', note: 4, commentaire: 'Les averses ont commence en debut d\'apres-midi.' }]
          : [];
        const rows: FeedbackDto[] = seed.map((entry, index) => ({
          ...entry, id: `${id}-${index + 1}`, date: new Date(now - (index + 1) * 3_600_000).toISOString(),
        }));
        const reviews: Review[] = rows.map((entry) => ({
          id: entry.id, author: entry.auteur, score: entry.note, comment: entry.commentaire,
          date: entry.date, reply: entry.reponse,
        }));
        reviews.push(...edits.rows().filter((row) => row.cityId === id));
        const overrides = managed.replies.rows();
        for (const [index, review] of reviews.entries()) {
          const reply = overrides.find((item) => item.id === review.id);
          if (reply) reviews[index] = { ...review, reply: reply.text ?? undefined };
        }
        reviews.sort((a, b) => (sort === 'rating' ? b.score - a.score : 0) || b.date.localeCompare(a.date));
        return {
          items: reviews.slice(page * size, (page + 1) * size),
          total: reviews.length,
        };
      })),
    };
  },
});
