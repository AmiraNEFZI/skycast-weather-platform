import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { firstValueFrom, Subject } from 'rxjs';
import { DEMO_CONFIG, LOCAL_DEMO_CONFIG } from '../../../core/config/demo-config';
import { Session, SESSION } from '../../../core/session/session-provider';
import { RemotePreferencesData } from './remote-preferences';

const user = 'http://localhost:8085/favorites/users/me';
const admin = 'http://localhost:8085/favorites/admin';
const tunis = { id: 'f1', userId: 'u1', cityId: 1, cityName: 'Tunis', alias: 'Maison', position: 1, isDefault: true };
const paris = { id: 'f2', userId: 'u1', cityId: 9, cityName: 'Paris', position: 2, isDefault: false };
const prefs = { temperatureUnit: 'celsius', windSpeedUnit: 'kmh', language: 'fr', theme: 'light' };

function setup(session: Session) {
  TestBed.configureTestingModule({ providers: [
    provideHttpClient(), provideHttpClientTesting(),
    { provide: DEMO_CONFIG, useValue: LOCAL_DEMO_CONFIG },
    { provide: SESSION, useValue: { current: signal(session), changes: new Subject<void>() } },
  ] });
  const data = TestBed.inject(RemotePreferencesData);
  TestBed.tick();
  return { data, http: TestBed.inject(HttpTestingController) };
}

describe('Favoris et préférences dans MS4', () => {
  afterEach(() => TestBed.inject(HttpTestingController).verify());

  function connected() {
    const context = setup({ role: 'user', accountId: 'u1', name: 'User' });
    context.http.expectOne(`${user}/favorites`).flush([tunis, paris]);
    context.http.expectOne(`${user}/preferences`).flush(prefs);
    return context;
  }

  it('charge les favoris et les préférences à la connexion', () => {
    const { data } = connected();
    expect(data.defaultCity()).toBe('1');
    expect(data.current()).toEqual({ temperature: 'C', wind: 'kmh', language: 'fr', theme: 'light' });
  });

  it('ajoute un favori et rafraîchit la liste', async () => {
    const { data, http } = connected();
    const before = data.revision();
    const done = firstValueFrom(data.add('2', 'Sousse', ' Mer '));
    const request = http.expectOne({ method: 'POST', url: `${user}/favorites` });
    expect(request.request.body).toEqual({ cityId: 2, cityName: 'Sousse', country: 'Tunisie', alias: 'Mer', position: 1 });
    request.flush({ ...tunis, id: 'f3', cityId: 2 });
    await done;
    expect(data.revision()).toBe(before + 1);
  });

  it('déplace un favori avec sa position dans MS4', async () => {
    const { data, http } = connected();
    const done = firstValueFrom(data.move('f2', -1));
    const request = http.expectOne({ method: 'PUT', url: `${user}/favorites/f2` });
    expect(request.request.body).toEqual({ cityId: 9, position: 1 });
    request.flush(paris);
    await done;
  });

  it.each([
    [409, 'Favorite already exists for this city', 'Cette ville est déjà dans les favoris.'],
    [409, 'Maximum 20 favorites allowed per user', 'Limite atteinte : 20 favoris au maximum.'],
    [404, 'City not found in MS1 (location-service)', 'Cette ville n’existe pas dans MS1.'],
    [503, 'MS1 (location-service) is unavailable', 'Impossible de vérifier la ville : MS1 est indisponible.'],
  ])('traduit l’erreur %i « %s »', async (status, message, expected) => {
    const { data, http } = connected();
    const done = firstValueFrom(data.add('2', 'Sousse', ''));
    http.expectOne({ method: 'POST', url: `${user}/favorites` }).flush({ message }, { status, statusText: 'Erreur' });
    await expect(done).rejects.toMatchObject({ status, message: expected });
  });

  it('enregistre puis réinitialise les préférences', async () => {
    const { data, http } = connected();
    const saving = firstValueFrom(data.save({ temperature: 'F', wind: 'mph', language: 'fr', theme: 'dark' }));
    const body = { temperatureUnit: 'fahrenheit', windSpeedUnit: 'mph', language: 'fr', theme: 'dark' };
    const request = http.expectOne({ method: 'PUT', url: `${user}/preferences` });
    expect(request.request.body).toEqual(body);
    request.flush(body);
    await saving;
    expect(data.current()?.temperature).toBe('F');
    const reset = firstValueFrom(data.save(null));
    http.expectOne({ method: 'DELETE', url: `${user}/preferences` }).flush(null);
    await reset;
    expect(data.current()?.temperature).toBe('C');
  });

  it('utilise les routes admin avec le compte propriétaire', async () => {
    const { data, http } = setup({ role: 'admin', accountId: 'a1', name: 'Admin' });
    const list = firstValueFrom(data.adminList('', ''));
    http.expectOne(`${admin}/favorites`).flush([tunis]);
    expect((await list)[0].owner).toBe('u1');
    expect(data.accounts().map((account) => account.value)).toEqual(['u1']);
    const removal = firstValueFrom(data.adminRemoveFavorite('u1', 'f1'));
    http.expectOne({ method: 'DELETE', url: `${admin}/users/u1/favorites/f1` }).flush(null);
    await removal;
  });
});
