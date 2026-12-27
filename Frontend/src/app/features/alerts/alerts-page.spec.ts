import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { signal } from '@angular/core';
import { of } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { SESSION } from '../../core/session/session-provider';
import { CITY_CATALOG } from '../locations/data/city-catalog';
import { City } from '../locations/location';
import { AlertMetric, AlertRuleDto, AlertRulesApi } from './data/alert-rules-api';
import { NotificationsApi } from './data/notifications-api';
import { SubscriptionsApi } from './data/subscriptions-api';
import { AlertsPanel } from './alerts-page';
import { Modal } from '../../shared/ui/modal';

const city: City = {
  id: '12', name: 'Tunis', country: 'Tunisie', latitude: 36.8, longitude: 10.2, timezone: 'Africa/Tunis',
};
const rule: AlertRuleDto = {
  id: 'rule-1', createurId: 'farmer-1', localisationId: 12,
  mesure: 'PROBABILITE_PLUIE', operateur: 'SUPERIEUR_OU_EGAL', seuil: 60,
  unite: 'POURCENT', active: true,
};

describe('AlertsPanel — règles MS5', () => {
  let rulesApi: {
    lister: ReturnType<typeof vi.fn>;
    creer: ReturnType<typeof vi.fn>;
    modifier: ReturnType<typeof vi.fn>;
    changerActivation: ReturnType<typeof vi.fn>;
    supprimer: ReturnType<typeof vi.fn>;
  };

  beforeEach(() => {
    rulesApi = {
      lister: vi.fn(() => of([])),
      creer: vi.fn(() => of(rule)),
      modifier: vi.fn(() => of(rule)),
      changerActivation: vi.fn(() => of(rule)),
      supprimer: vi.fn(() => of(undefined)),
    };

    TestBed.configureTestingModule({
      imports: [AlertsPanel],
      providers: [
        provideRouter([]),
        { provide: AlertRulesApi, useValue: rulesApi },
        { provide: NotificationsApi, useValue: { lister: () => of([]), compterNonLues: () => of({ nombre: 0 }), marquerCommeLue: () => of({}) } },
        { provide: SubscriptionsApi, useValue: { lister: () => of([]), ajouter: () => of({}), retirer: () => of(undefined) } },
        { provide: SESSION, useValue: { current: signal({ role: 'user', accountId: 'farmer-1', name: 'Farmer 1' }), changes: of(undefined) } },
        { provide: CITY_CATALOG, useValue: { search: () => of([city]), find: () => of(city), nearby: () => of([]) } },
      ],
    });
  });

  it('lists the rules returned by MS5 with the city name', async () => {
    rulesApi.lister.mockReturnValue(of([rule]));
    const fixture = TestBed.createComponent(AlertsPanel);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('Tunis');
    expect(fixture.nativeElement.textContent).toContain('Probabilité de pluie prévue');
    expect(fixture.nativeElement.textContent).toContain('60');
  });

  it('offers exactly the four alert metrics supported by MS5', () => {
    const fixture = TestBed.createComponent(AlertsPanel);
    fixture.detectChanges();
    const component = fixture.componentInstance as unknown as {
      open(modal: Modal, trigger: HTMLElement): void;
    };
    component.open({ show: vi.fn() } as unknown as Modal, document.createElement('button'));
    fixture.detectChanges();

    const options = [...fixture.nativeElement.querySelectorAll('select[name="measure"] option')]
      .map((option: Element) => (option as HTMLOptionElement).value);
    expect(options).toEqual(['TEMPERATURE', 'PROBABILITE_PLUIE', 'AQI', 'UV'] satisfies AlertMetric[]);
  });

  it('creates a rain probability rule with the backend field names and no source field', () => {
    const fixture = TestBed.createComponent(AlertsPanel);
    fixture.detectChanges();
    const component = fixture.componentInstance as unknown as {
      open(modal: Modal, trigger: HTMLElement): void;
      chooseCity(value: City): void;
      changeMetric(value: string): void;
      save(event: SubmitEvent, modal: Modal): void;
    };
    const modal = { show: vi.fn(), close: vi.fn() } as unknown as Modal;
    component.open(modal, document.createElement('button'));
    component.chooseCity(city);
    component.changeMetric('PROBABILITE_PLUIE');

    const form = document.createElement('form');
    const operator = document.createElement('select');
    operator.name = 'operator';
    operator.innerHTML = '<option value="SUPERIEUR_OU_EGAL" selected>≥</option>';
    const threshold = document.createElement('input');
    threshold.name = 'threshold';
    threshold.value = '60';
    form.append(operator, threshold);
    const event = { currentTarget: form, preventDefault: vi.fn() } as unknown as SubmitEvent;

    component.save(event, modal);

    expect(rulesApi.creer).toHaveBeenCalledWith({
      localisationId: 12,
      mesure: 'PROBABILITE_PLUIE',
      operateur: 'SUPERIEUR_OU_EGAL',
      seuil: 60,
      active: true,
    });
  });

  it('accepts a single exact city search result when Enter submits the form', async () => {
    const fixture = TestBed.createComponent(AlertsPanel);
    fixture.detectChanges();
    const component = fixture.componentInstance as unknown as {
      open(modal: Modal, trigger: HTMLElement): void;
      searchCity(value: string): void;
      save(event: SubmitEvent, modal: Modal): void;
    };
    const modal = { show: vi.fn(), close: vi.fn() } as unknown as Modal;
    component.open(modal, document.createElement('button'));
    component.searchCity('Tunis');
    fixture.detectChanges();
    await fixture.whenStable();

    const form = document.createElement('form');
    const operator = document.createElement('select');
    operator.name = 'operator';
    operator.innerHTML = '<option value="SUPERIEUR" selected>&gt;</option>';
    const threshold = document.createElement('input');
    threshold.name = 'threshold';
    threshold.value = '38';
    form.append(operator, threshold);
    component.save({ currentTarget: form, preventDefault: vi.fn() } as unknown as SubmitEvent, modal);

    expect(rulesApi.creer).toHaveBeenCalledWith({
      localisationId: 12,
      mesure: 'TEMPERATURE',
      operateur: 'SUPERIEUR',
      seuil: 38,
      active: true,
    });
  });

  it('shows a concise city-and-threshold summary for a rule notification', async () => {
    rulesApi.lister.mockReturnValue(of([rule]));
    const fixture = TestBed.createComponent(AlertsPanel);
    fixture.detectChanges();
    await fixture.whenStable();
    const component = fixture.componentInstance as unknown as {
      notificationMessage(notice: { type: string; referenceId: string; message: string }): string;
    };

    const summary = component.notificationMessage({
      type: 'ALERTE_PROBABILITE_PLUIE',
      referenceId: 'forecast:rule-1:snapshot-1',
      message: 'Probabilité de pluie prévue : 75 % pour la ville 12. Votre condition >= 60 % est satisfaite.',
    });

    expect(summary).toContain('Tunis');
    expect(summary).toContain('75 %');
    expect(summary).toContain('≥ 60 %');
    expect(summary).not.toContain('ville 12');
  });
});
