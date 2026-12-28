import { catchError, Observable, of, throwError } from 'rxjs';
import { ApiError } from '../../../core/auth/api-error';
import type { Granularite, PointEvolution, SourceDonnees, StatutImport } from './history-models';

export interface HistoryPeriod {
  readonly from: string;
  readonly to: string;
}

export interface ComparisonPeriods {
  readonly periodAFrom: string;
  readonly periodATo: string;
  readonly periodBFrom: string;
  readonly periodBTo: string;
}

export type PeriodPreset = '30d' | '1y' | '5y';

export const sourceLabels: Record<SourceDonnees, string> = {
  MANUEL: 'Manuel',
  OPEN_METEO: 'Open-Meteo',
  MS3: 'MS3',
};

export const statusLabels: Record<StatutImport, string> = {
  SUCCESS: 'Succès',
  PARTIAL: 'Partiel',
  FAILED: 'Échec',
};

export const granularityLabels: Record<Granularite, string> = {
  DAY: 'Jour',
  WEEK: 'Semaine',
  MONTH: 'Mois',
};

const monthDay = new Intl.DateTimeFormat('fr-FR', { day: 'numeric', month: 'short', timeZone: 'UTC' });
const monthYear = new Intl.DateTimeFormat('fr-FR', { month: 'short', year: 'numeric', timeZone: 'UTC' });
const shortDate = new Intl.DateTimeFormat('fr-FR', { day: '2-digit', month: '2-digit', year: 'numeric', timeZone: 'UTC' });

export function toIsoDate(date: Date): string {
  const year = date.getFullYear();
  const month = String(date.getMonth() + 1).padStart(2, '0');
  const day = String(date.getDate()).padStart(2, '0');
  return `${year}-${month}-${day}`;
}

function isoDate(value: string): Date {
  const [year, month, day] = value.split('-').map(Number);
  return new Date(year, (month ?? 1) - 1, day ?? 1);
}

export function shiftYears(value: string, years: number): string {
  const date = isoDate(value);
  const targetMonth = date.getMonth();
  date.setFullYear(date.getFullYear() + years);
  if (date.getMonth() !== targetMonth) date.setDate(0);
  return toIsoDate(date);
}

export function periodForPreset(preset: PeriodPreset, today = new Date()): HistoryPeriod {
  const to = toIsoDate(today);
  if (preset === '30d') {
    const from = new Date(today);
    from.setDate(from.getDate() - 30);
    return { from: toIsoDate(from), to };
  }
  return { from: shiftYears(to, preset === '1y' ? -1 : -5), to };
}

export function defaultHistoryPeriod(today = new Date()): HistoryPeriod {
  return periodForPreset('5y', today);
}

export function defaultComparison(period: HistoryPeriod): ComparisonPeriods {
  const periodBFrom = shiftYears(period.to, -1);
  return {
    periodAFrom: shiftYears(period.to, -2),
    periodATo: periodBFrom,
    periodBFrom,
    periodBTo: period.to,
  };
}

export function evolutionLabel(point: PointEvolution, granularity: Granularite): string {
  if (granularity === 'WEEK') return point.label;
  const date = new Date(`${point.dateDebut}T00:00:00Z`);
  return (granularity === 'DAY' ? monthDay : monthYear).format(date);
}

export function formatShortDate(value: string): string {
  return shortDate.format(new Date(`${value}T00:00:00Z`));
}

export function formatNumberInput(value: number | null | undefined): string {
  return value === null || value === undefined ? '' : String(value);
}

export function parseOptionalNumber(value: string | null | undefined): number | null {
  const trimmed = value?.trim() ?? '';
  if (!trimmed) return null;
  return Number(trimmed);
}

export function nullOnNotFound<T>(): (source: Observable<T>) => Observable<T | null> {
  return (source) => source.pipe(catchError((error: unknown) => {
    if (error instanceof ApiError && error.status === 404) return of<T | null>(null);
    return throwError(() => error);
  }));
}

/**
 * Certaines analyses MS7 répondent 400 quand l'historique est vide ou trop court
 * (comparaison de périodes, historique vs météo actuelle). Ce n'est pas une panne :
 * l'interface doit afficher un état vide plutôt qu'une erreur.
 */
export function nullOnMissingHistory<T>(): (source: Observable<T>) => Observable<T | null> {
  return (source) => source.pipe(catchError((error: unknown) => {
    if (error instanceof ApiError && (error.status === 400 || error.status === 404)) {
      return of<T | null>(null);
    }
    return throwError(() => error);
  }));
}
