import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { firstValueFrom, Subject } from 'rxjs';
import { DEMO_CONFIG, LOCAL_DEMO_CONFIG } from '../../../core/config/demo-config';
import { Session, SESSION } from '../../../core/session/session-provider';
import { Ms4Language } from './ms4-language';
import { PreferencesData } from './preferences';
import { RemotePreferencesData } from './remote-preferences';

const user = 'http://localhost:8085/favorites/users/me';
const prefs = { temperatureUnit: 'celsius', windSpeedUnit: 'kmh', language: 'fr', theme: 'light' };

function setup(session: Session) {
  localStorage.removeItem('skycast-ms4-admin-language');
  TestBed.configureTestingModule({ providers: [
    provideHttpClient(), provideHttpClientTesting(),
    { provide: DEMO_CONFIG, useValue: LOCAL_DEMO_CONFIG },
    { provide: PreferencesData, useExisting: RemotePreferencesData },
    { provide: SESSION, useValue: { current: signal(session), changes: new Subject<void>() } },
  ] });
  const language = TestBed.inject(Ms4Language);
  TestBed.tick();
  return { language, data: TestBed.inject(PreferencesData), http: TestBed.inject(HttpTestingController) };
}

describe('Langue des pages de MS4', () => {
  it('enregistre l’anglais dans MS4 puis traduit les textes', async () => {
    const { language, data, http } = setup({ role: 'user', accountId: 'u1', name: 'User' });
    http.expectOne(`${user}/favorites`).flush([]);
    http.expectOne(`${user}/preferences`).flush(prefs);
    expect(language.text('Mes favoris')).toBe('Mes favoris');
    const saving = firstValueFrom(data.saveLanguage('en'));
    const request = http.expectOne({ method: 'PUT', url: `${user}/preferences` });
    expect(request.request.body).toEqual({ language: 'en' });
    request.flush({ ...prefs, language: 'en' });
    await saving;
    expect(language.text('Mes favoris')).toBe('My favorites');
    expect(language.text('Retirer {name} de vos favoris ?', { name: 'Sfax' })).toBe('Remove Sfax from your favorites?');
    expect(language.text('Texte inconnu')).toBe('Texte inconnu');
  });

  it('retrouve l’anglais enregistré à la connexion', () => {
    const { language, http } = setup({ role: 'user', accountId: 'u1', name: 'User' });
    http.expectOne(`${user}/favorites`).flush([]);
    http.expectOne(`${user}/preferences`).flush({ ...prefs, language: 'en' });
    expect(language.current()).toBe('en');
  });

  it('garde le choix de l’admin dans le navigateur', () => {
    const { language } = setup({ role: 'admin', accountId: 'a1', name: 'Admin' });
    expect(language.current()).toBe('fr');
    language.chooseForAdmin('en');
    expect(language.text('Compte 1234abcd')).toBe('Account 1234abcd');
    expect(localStorage.getItem('skycast-ms4-admin-language')).toBe('en');
    language.chooseForAdmin('fr');
  });
});
