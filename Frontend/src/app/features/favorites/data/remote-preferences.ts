import { HttpClient, HttpErrorResponse, HttpParams } from '@angular/common/http';
import { computed, effect, inject, Injectable, signal, untracked } from '@angular/core';
import { catchError, map, Observable, tap, throwError } from 'rxjs';
import { ApiError, toApiError } from '../../../core/auth/api-error';
import { API_BASE_URL } from '../../../core/config/api-config';
import { Theme } from '../../../core/config/demo-config';
import { PrivateAccess, SessionAccessError } from '../../../core/session/private-access';
import { CityId } from '../../locations/location';
import { AccountChoice, defaults, Favorite, Language, Preferences, PreferencesData } from './preferences';

/** Favori renvoyé par MS4 (FavoriteDTO). */
interface FavoriteDto {
  id: string;
  userId: string;
  cityId: number;
  cityName?: string;
  alias?: string;
  position: number;
  isDefault?: boolean;
}

/** Préférences renvoyées par MS4 (UserPreferencesDTO). */
interface PreferencesDto {
  temperatureUnit: 'celsius' | 'fahrenheit';
  windSpeedUnit: Preferences['wind'];
  language: string;
  theme: Theme;
}

/** La Gateway réécrit /favorites/** en /api/** et envoie la requête à MS4. */
const MS4_URL = `${API_BASE_URL}/favorites`;
const MY_FAVORITES = `${MS4_URL}/users/me/favorites`;
const MY_PREFERENCES = `${MS4_URL}/users/me/preferences`;

/** Favoris et préférences lus et enregistrés dans MS4 (mode Keycloak). */
@Injectable({ providedIn: 'root' })
export class RemotePreferencesData extends PreferencesData {
  private readonly http = inject(HttpClient);
  private readonly access = inject(PrivateAccess);
  private readonly mine = signal<readonly FavoriteDto[]>([]);
  private readonly everyone = signal<readonly FavoriteDto[]>([]);
  private readonly saved = signal<Preferences | undefined>(undefined);
  private readonly userIds = signal<readonly string[]>([], { equal: (a, b) => a.join() === b.join() });
  private readonly userId = computed(() => {
    const account = this.session.current();
    return account.role === 'user' ? account.accountId : null;
  });

  override readonly remote = true;
  override readonly current = this.saved.asReadonly();
  override readonly defaultCity = computed(() => {
    const row = this.mine().find((favorite) => favorite.isDefault);
    return row ? String(row.cityId) : null;
  });
  // MS4 ne connaît que l'identifiant Keycloak du compte, pas son nom.
  override readonly accounts = computed<readonly AccountChoice[]>(() =>
    this.userIds().map((id) => ({ value: id, label: `Compte ${id.slice(0, 8)}` })));

  constructor() {
    super();
    effect(() => {
      const id = this.userId();
      untracked(() => {
        this.mine.set([]);
        this.saved.set(undefined);
        if (!id) return;
        const ignore = { error: (error: unknown) => console.warn('[MS4] Chargement impossible', error) };
        this.list().subscribe(ignore);
        this.access.run('user', () => this.http.get<PreferencesDto>(MY_PREFERENCES))
          .subscribe({ ...ignore, next: (dto) => this.saved.set(fromDto(dto)) });
      });
    });
  }

  // --- Utilisateur : ses favoris ---

  override list(): Observable<Favorite[]> {
    return this.call('user', this.http.get<FavoriteDto[]>(MY_FAVORITES)).pipe(
      tap((rows) => this.mine.set(rows)),
      map((rows) => rows.map((row) => this.toFavorite(row))),
    );
  }

  override hasFavoriteCity(id: CityId): boolean {
    return [...this.mine(), ...this.everyone()].some((row) => String(row.cityId) === id);
  }

  override add(cityId: CityId, cityName: string, alias: string): Observable<void> {
    return this.userChange(this.http.post(MY_FAVORITES, this.creation(cityId, cityName, alias)));
  }

  override rename(id: string, alias: string): Observable<void> {
    return this.edit(id, (row) => ({ alias: alias.trim(), position: row.position }));
  }

  override remove(id: string): Observable<void> {
    return this.userChange(this.http.delete(`${MY_FAVORITES}/${id}`));
  }

  override setDefault(id: string): Observable<void> {
    return this.userChange(this.http.put(`${MY_FAVORITES}/${id}/default`, null));
  }

  override move(id: string, direction: -1 | 1): Observable<void> {
    return this.edit(id, (row) => ({ position: row.position + direction }));
  }

  // --- Utilisateur : ses préférences ---

  override save(value: Preferences | null): Observable<void> {
    const request: Observable<Preferences> = value
      ? this.http.put<PreferencesDto>(MY_PREFERENCES, toDto(value)).pipe(map(fromDto))
      : this.http.delete(MY_PREFERENCES).pipe(map(() => ({ ...defaults })));
    return this.call('user', request).pipe(map((saved) => this.saved.set(saved)));
  }

  override saveTheme(theme: Theme): Observable<void> {
    return this.call('user', this.http.put<PreferencesDto>(MY_PREFERENCES, { theme }))
      .pipe(map((dto) => this.saved.set(fromDto(dto))));
  }

  override saveLanguage(language: Language): Observable<void> {
    return this.call('user', this.http.put<PreferencesDto>(MY_PREFERENCES, { language }))
      .pipe(map((dto) => this.saved.set(fromDto(dto))));
  }

  // --- Admin : favoris et préférences de tous les comptes ---

  override adminList(owner: string, city: CityId): Observable<Favorite[]> {
    let params = new HttpParams();
    if (owner) params = params.set('userId', owner);
    if (city) params = params.set('cityId', city);
    return this.call('admin', this.http.get<FavoriteDto[]>(`${MS4_URL}/admin/favorites`, { params })).pipe(
      tap((rows) => {
        this.everyone.set(rows);
        this.userIds.update((known) => [...new Set([...known, ...rows.map((row) => row.userId)])].sort());
      }),
      map((rows) => rows.map((row) => this.toFavorite(row))),
    );
  }

  override adminSaveFavorite(value: Omit<Favorite, 'id'>, id?: string): Observable<void> {
    const url = this.adminUrl(value.owner, 'favorites');
    if (!id) return this.adminChange(this.http.post(url, this.creation(value.cityId, value.cityName, value.alias)));
    return this.adminEdit(value.owner, id, (row) => ({ alias: value.alias.trim(), position: row.position }));
  }

  override adminRemoveFavorite(owner: string, id: string): Observable<void> {
    return this.adminChange(this.http.delete(`${this.adminUrl(owner, 'favorites')}/${id}`));
  }

  override adminMoveFavorite(owner: string, id: string, direction: -1 | 1): Observable<void> {
    return this.adminEdit(owner, id, (row) => ({ position: row.position + direction }));
  }

  override adminPreferences(owner: string): Observable<Preferences> {
    return this.call('admin', this.http.get<PreferencesDto>(this.adminUrl(owner, 'preferences'))).pipe(map(fromDto));
  }

  override adminSavePreferences(owner: string, value: Preferences | null): Observable<void> {
    const url = this.adminUrl(owner, 'preferences');
    return this.adminChange(value ? this.http.put(url, toDto(value)) : this.http.delete(url));
  }

  // --- Outils ---

  private adminUrl(owner: string, resource: 'favorites' | 'preferences'): string {
    return `${MS4_URL}/admin/users/${encodeURIComponent(owner)}/${resource}`;
  }

  private creation(cityId: CityId, cityName: string, alias: string) {
    const country = this.catalog.publicCities().find((city) => city.id === cityId)?.country;
    // position est obligatoire dans la requête, mais MS4 la recalcule.
    return { cityId: Number(cityId), cityName, country, alias: alias.trim(), position: 1 };
  }

  private edit(id: string, update: (row: FavoriteDto) => object): Observable<void> {
    const row = this.mine().find((favorite) => favorite.id === id);
    if (!row) return throwError(() => new SessionAccessError(404));
    return this.userChange(this.http.put(`${MY_FAVORITES}/${id}`, { cityId: row.cityId, ...update(row) }));
  }

  private adminEdit(owner: string, id: string, update: (row: FavoriteDto) => object): Observable<void> {
    const row = this.everyone().find((favorite) => favorite.id === id);
    if (!row) return throwError(() => new SessionAccessError(404));
    return this.adminChange(this.http.put(`${this.adminUrl(owner, 'favorites')}/${id}`, { cityId: row.cityId, ...update(row) }));
  }

  private userChange(request: Observable<unknown>): Observable<void> {
    return this.call('user', request).pipe(map(() => this.revision.update((value) => value + 1)));
  }

  private adminChange(request: Observable<unknown>): Observable<void> {
    return this.call('admin', request).pipe(map(() => this.admin.touch()));
  }

  private call<T>(role: 'user' | 'admin', request: Observable<T>): Observable<T> {
    return this.access.run(role, () => request).pipe(catchError((error: unknown) => throwError(() => readable(error))));
  }

  private toFavorite(row: FavoriteDto): Favorite {
    const cityId = String(row.cityId);
    const cityName = row.cityName || this.catalog.publicCities().find((city) => city.id === cityId)?.name || `Ville ${cityId}`;
    return { id: row.id, owner: row.userId, cityId, cityName, alias: row.alias ?? '', isDefault: row.isDefault ?? false };
  }
}

function readable(error: unknown): unknown {
  if (!(error instanceof HttpErrorResponse)) return error;
  const message = String(error.error?.message ?? '');
  if (error.status === 409) {
    return new ApiError(message.startsWith('Maximum')
      ? 'Limite atteinte : 20 favoris au maximum.' : 'Cette ville est déjà dans les favoris.', 409);
  }
  if (error.status === 404 && message.startsWith('City')) return new ApiError('Cette ville n’existe pas dans MS1.', 404);
  if (error.status === 503 && message.startsWith('MS1')) {
    return new ApiError('Impossible de vérifier la ville : MS1 est indisponible.', 503);
  }
  return toApiError(error);
}

function fromDto(dto: PreferencesDto): Preferences {
  return {
    temperature: dto.temperatureUnit === 'fahrenheit' ? 'F' : 'C', wind: dto.windSpeedUnit,
    language: dto.language === 'en' ? 'en' : 'fr', theme: dto.theme,
  };
}

function toDto(value: Preferences): PreferencesDto {
  return {
    temperatureUnit: value.temperature === 'F' ? 'fahrenheit' : 'celsius',
    windSpeedUnit: value.wind, language: value.language, theme: value.theme,
  };
}
