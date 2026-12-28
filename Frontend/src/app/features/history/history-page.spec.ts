import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { FormGroup } from '@angular/forms';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { ApiError } from '../../core/auth/api-error';
import { KeycloakService } from '../../core/auth/keycloak-service';
import { DEMO_CONFIG, LOCAL_DEMO_CONFIG } from '../../core/config/demo-config';
import { SESSION, Session } from '../../core/session/session-provider';
import { PreferencesData } from '../favorites/data/preferences';
import { CITY_CATALOG } from '../locations/data/city-catalog';
import { City } from '../locations/location';
import { HistoryApi } from './data/history-api';
import {
  defaultHistoryPeriod,
  evolutionLabel,
  periodForPreset,
  toIsoDate,
} from './data/history-format';
import type {
  ClimatologieMensuelleDto,
  ComparaisonPeriodesDto,
  EvolutionDto,
  ImportLogDto,
  ImportResponse,
  IndicateursClimatiquesDto,
  ObservationDto,
  ObservationRequest,
  PageResponse,
  RecordsClimatiquesDto,
  StatistiquesDto,
  VsCurrentDto,
} from './data/history-models';
import { HistoryPage } from './history-page';
import type { Modal } from '../../shared/ui/modal';

const city: City = {
  id: '1',
  name: 'Tunis',
  country: 'Tunisie',
  latitude: 36.8065,
  longitude: 10.1815,
  timezone: 'Africa/Tunis',
};

const stats: StatistiquesDto = {
  villeId: '1',
  villeNom: 'Tunis',
  dateDebut: '2021-12-28',
  dateFin: '2026-12-28',
  tempMinAbsolue: 3.2,
  tempMaxAbsolue: 45.1,
  tempMoyenne: 21.4,
  ecartTypeTemp: 6.2,
  totalPluieMm: 420.5,
  nbJoursPluie: 60,
  ventMaxAbsolu: 90,
  jourPlusChaud: { date: '2026-07-12', temperature: 45.1, description: 'Canicule' },
  jourPlusFroid: { date: '2022-01-15', temperature: 3.2, description: 'Nuit froide' },
  nbObservations: 365,
};

const evolution: EvolutionDto = {
  villeId: '1',
  villeNom: 'Tunis',
  dateDebut: '2026-01-01',
  dateFin: '2026-12-31',
  granularite: 'MONTH',
  serie: [{
    label: '2026-01',
    dateDebut: '2026-01-01',
    dateFin: '2026-01-31',
    tempMoyenne: 12.4,
    precipitationTotale: 45.2,
    ventMaxMoyen: 30,
    nbObservations: 31,
  }],
};

const observation: ObservationDto = {
  id: 7,
  villeId: '1',
  villeNom: 'Tunis',
  dateObservation: '2026-12-20',
  tempMin: 10,
  tempMax: 18,
  tempMoy: 14,
  precipitationMm: 0,
  ventMaxKmh: 22,
  humiditePct: 70,
  source: 'OPEN_METEO',
  createdAt: '2026-12-20T01:00:00Z',
  updatedAt: '2026-12-20T01:00:00Z',
};

const observationPage: PageResponse<ObservationDto> = {
  content: [observation],
  totalElements: 1,
  totalPages: 1,
  number: 0,
  size: 10,
  first: true,
  last: true,
};

const normals: ClimatologieMensuelleDto = {
  villeId: '1',
  villeNom: 'Tunis',
  dateDebut: '2021-01-01',
  dateFin: '2026-12-28',
  nbAnnees: 5,
  nbObservations: 365,
  moisPlusChaud: 'Juillet',
  moisPlusFroid: 'Janvier',
  moisPlusPluvieux: 'Octobre',
  moisPlusSec: 'Juillet',
  mois: [{
    mois: 1,
    libelle: 'Janvier',
    nbObservations: 30,
    nbAnneesObservees: 5,
    tempMinMoyenne: 7.2,
    tempMaxMoyenne: 16.1,
    tempMoyenne: 11.5,
    precipitationMoyenneMm: 60.4,
    nbJoursPluieMoyen: 7.5,
    ventMaxMoyenKmh: 28,
    humiditeMoyennePct: 72,
  }],
};

const records: RecordsClimatiquesDto = {
  villeId: '1',
  villeNom: 'Tunis',
  dateDebut: '2021-01-01',
  dateFin: '2026-12-28',
  nbObservations: 365,
  tempMaxRecord: { date: '2026-07-12', valeur: 45.1 },
  tempMinRecord: { date: '2022-01-15', valeur: 3.2 },
  pluieMaxRecord: { date: '2025-10-09', valeur: 88 },
  ventMaxRecord: { date: '2026-03-02', valeur: 90 },
  humiditeMaxRecord: { date: '2024-11-11', valeur: 98 },
};

const indicators: IndicateursClimatiquesDto = {
  villeId: '1',
  villeNom: 'Tunis',
  dateDebut: '2021-12-28',
  dateFin: '2026-12-28',
  nbObservations: 365,
  joursEte: 140,
  joursChauds: 95,
  joursTresChauds: 20,
  nuitsTropicales: 60,
  joursGel: 0,
  joursPluvieux: 60,
  joursFortePluie: 8,
  joursSecs: 305,
  plusLongueSecheresseJours: 120,
  plusLonguePeriodePluvieuseJours: 5,
  plusLongueVagueChaleurJours: 6,
  degresJoursCroissanceBase10: 3100.5,
};

const vsCurrent: VsCurrentDto = {
  villeId: '1',
  villeNom: 'Tunis',
  historique: {
    description: 'Moyenne des 5 dernières années pour ce jour',
    tempMoyenne: 14.2,
    tempMin: 9.1,
    tempMax: 19.4,
    nbAnneesDisponibles: 5,
  },
  current: {
    source: 'MS3',
    tempMoyenne: 16.1,
    tempMin: 10.4,
    tempMax: 21,
    messageIndisponibilite: null,
  },
  ecart: { ecartTempMoyenne: 1.9, tendance: 'Plus chaud que la normale' },
  interpretation: 'La journée est plus chaude que la normale historique.',
};

const comparison: ComparaisonPeriodesDto = {
  villeId: '1',
  villeNom: 'Tunis',
  periodeA: {
    dateDebut: '2024-12-28',
    dateFin: '2025-12-28',
    tempMoyenne: 20.5,
    totalPluieMm: 400,
    ventMaxMoyen: 27,
    nbObservations: 365,
  },
  periodeB: {
    dateDebut: '2025-12-28',
    dateFin: '2026-12-28',
    tempMoyenne: 21.8,
    totalPluieMm: 420,
    ventMaxMoyen: 29,
    nbObservations: 365,
  },
  ecarts: {
    ecartTempAbsolu: 1.3,
    ecartTempPourcent: 6.3,
    ecartPluieAbsolu: 20,
    ecartPluiePourcent: 5,
    interpretation: 'Période B plus chaude et plus pluvieuse',
  },
};

const importResponse: ImportResponse = {
  importLogId: 3,
  villeId: '1',
  villeNom: 'Tunis',
  nbLignesImportees: 31,
  statut: 'SUCCESS',
  message: '31 jours importés depuis Open-Meteo',
  importeA: '2026-12-28T10:00:00Z',
};

const importLog: ImportLogDto = {
  id: 3,
  villeId: '1',
  dateDebut: '2026-01-01',
  dateFin: '2026-01-31',
  nbLignes: 31,
  statut: 'SUCCESS',
  message: '31 jours importés depuis Open-Meteo',
  createdAt: '2026-12-28T10:00:00Z',
};

function createApi() {
  return {
    getObservations: vi.fn(() => of(observationPage)),
    createObservation: vi.fn((request: ObservationRequest) => of({ ...observation, ...request })),
    updateObservation: vi.fn((id: number, request: ObservationRequest) => of({ ...observation, id, ...request })),
    deleteObservation: vi.fn(() => of(undefined)),
    deleteCityObservations: vi.fn(() => of({ villeId: '1', nbSupprimees: 5 })),
    getStats: vi.fn(() => of(stats)),
    getEvolution: vi.fn(() => of(evolution)),
    getClimateNormals: vi.fn(() => of(normals)),
    getRecords: vi.fn(() => of(records)),
    getIndicators: vi.fn(() => of(indicators)),
    getVsCurrent: vi.fn(() => of(vsCurrent)),
    comparePeriods: vi.fn(() => of(comparison)),
    exportCsv: vi.fn(() => of(new Blob(['date_observation'], { type: 'text/csv' }))),
    importHistorical: vi.fn(() => of(importResponse)),
    getImports: vi.fn(() => of<PageResponse<ImportLogDto>>({
      content: [importLog],
      totalElements: 1,
      totalPages: 1,
      number: 0,
      size: 10,
      first: true,
      last: true,
    })),
    syncCurrent: vi.fn(() => of({ ...observation, source: 'MS3' as const })),
  };
}

type HistoryApiMock = ReturnType<typeof createApi>;
type PageInternals = {
  compareForm: FormGroup;
  importForm: FormGroup;
  observationForm: FormGroup;
  syncCurrent(): void;
  runImport(): void;
  compare(): void;
  saveObservation(modal: Modal): void;
  openDeleteAll(modal: Modal, trigger: HTMLElement): void;
  confirmDeleteAll(modal: Modal): void;
};

describe('HistoryPage — MS7', () => {
  let api: HistoryApiMock;

  beforeEach(() => {
    api = createApi();
  });

  function mount(session: Session) {
    const current = signal(session);
    const login = vi.fn();
    TestBed.configureTestingModule({
      imports: [HistoryPage],
      providers: [
        provideRouter([]),
        { provide: DEMO_CONFIG, useValue: { ...LOCAL_DEMO_CONFIG, responseDelayMs: 0 } },
        { provide: SESSION, useValue: { current, changes: of(undefined) } },
        { provide: PreferencesData, useValue: { current: signal(undefined), saveTheme: vi.fn() } },
        { provide: KeycloakService, useValue: { login } },
        { provide: HistoryApi, useValue: api },
        {
          provide: CITY_CATALOG,
          useValue: {
            find: (id: string) => of(id === city.id ? city : undefined),
            search: () => of([city]),
            nearby: () => of([]),
          },
        },
      ],
    });
    const fixture = TestBed.createComponent(HistoryPage);
    return { fixture, login, current };
  }

  async function settle(fixture: ComponentFixture<HistoryPage>) {
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
  }

  it('affiche une invitation à se connecter aux visiteurs sans appeler MS7', async () => {
    const { fixture, login } = mount({ role: 'visitor' });
    await settle(fixture);

    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('Explorez le climat passé de vos villes');
    expect(text).toContain('Se connecter pour voir l’historique');
    expect(api.getStats).not.toHaveBeenCalled();
    expect(api.getEvolution).not.toHaveBeenCalled();
    expect(api.getObservations).not.toHaveBeenCalled();

    const button = (fixture.nativeElement as HTMLElement)
      .querySelector<HTMLButtonElement>('.intro-card button');
    button?.click();
    expect(login).toHaveBeenCalledOnce();
  });

  it('charge la vue d’ensemble d’une ville pour un utilisateur connecté', async () => {
    const { fixture } = mount({ role: 'user', accountId: 'user-1', name: 'Amel' });
    await settle(fixture);

    const period = defaultHistoryPeriod();
    expect(api.getStats).toHaveBeenCalledWith(city.id, period.from, period.to);
    expect(api.getEvolution).toHaveBeenCalledWith(city.id, period.from, period.to, 'MONTH');

    const element = fixture.nativeElement as HTMLElement;
    const text = element.textContent ?? '';
    expect(text).toContain('Tunis');
    expect(text).toContain('365');
    expect(text).toContain('21,4');
    expect(text).toContain('Évolution sur la période');
    expect(text).toContain(evolutionLabel(evolution.serie[0], 'MONTH'));

    const tabs = [...element.querySelectorAll<HTMLButtonElement>('[role="tab"]')]
      .map((tab) => tab.textContent?.trim());
    expect(tabs).toEqual(['Vue d’ensemble', 'Climat & records', 'Comparaison', 'Observations']);
    expect(text).not.toContain('Administration');
    expect(api.createObservation).not.toHaveBeenCalled();
    expect(api.importHistorical).not.toHaveBeenCalled();
    expect(api.syncCurrent).not.toHaveBeenCalled();
  });

  it('affiche les états vides et erreurs avec possibilité de réessayer', async () => {
    api.getStats.mockReturnValueOnce(throwError(() => new ApiError('Introuvable', 404)));
    api.getEvolution.mockReturnValueOnce(throwError(() => new ApiError('Erreur interne', 500)));

    const { fixture } = mount({ role: 'user', accountId: 'user-1', name: 'Amel' });
    await settle(fixture);

    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('Aucune observation sur cette période');
    expect(text).toContain('L’évolution climatique est indisponible.');

    api.getEvolution.mockReturnValue(of(evolution));
    const retry = (fixture.nativeElement as HTMLElement).querySelector<HTMLButtonElement>('.state button');
    retry?.click();
    await settle(fixture);

    expect(api.getEvolution).toHaveBeenCalledTimes(2);
    const refreshed = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(refreshed).toContain(evolutionLabel(evolution.serie[0], 'MONTH'));
    expect(refreshed).toContain('Aucune observation sur cette période');
  });

  it('affiche des états vides, pas des erreurs, quand l’historique manque pour comparer', async () => {
    api.getVsCurrent.mockReturnValueOnce(throwError(() => new ApiError('Aucune donnée historique pour ce jour', 400)));
    api.comparePeriods.mockReturnValueOnce(throwError(() => new ApiError('Données insuffisantes pour la comparaison', 400)));

    const { fixture } = mount({ role: 'user', accountId: 'user-1', name: 'Amel' });
    await settle(fixture);

    const element = fixture.nativeElement as HTMLElement;
    const compareTab = [...element.querySelectorAll<HTMLButtonElement>('[role="tab"]')]
      .find((tab) => tab.textContent?.includes('Comparaison'));
    compareTab?.click();
    await settle(fixture);

    let text = element.textContent ?? '';
    expect(text).toContain('Aucune moyenne historique pour ce jour.');
    expect(text).not.toContain('La comparaison avec la météo actuelle est indisponible.');

    const page = fixture.componentInstance as unknown as PageInternals;
    const period = periodForPreset('30d');
    page.compareForm.setValue({
      periodAFrom: period.from,
      periodATo: period.to,
      periodBFrom: period.from,
      periodBTo: period.to,
    });
    page.compare();
    await settle(fixture);

    text = element.textContent ?? '';
    expect(text).toContain('Données insuffisantes pour cette comparaison.');
    expect(text).not.toContain('Impossible de comparer ces périodes');
  });

  it('oriente l’administrateur vers l’import quand la ville n’a aucune donnée', async () => {
    api.getStats.mockReturnValueOnce(throwError(() => new ApiError('Aucune observation pour la ville', 404)));
    api.getEvolution.mockReturnValueOnce(throwError(() => new ApiError('Aucune observation pour la ville', 404)));

    const { fixture } = mount({ role: 'admin', accountId: 'admin-1', name: 'Lina' });
    await settle(fixture);

    const element = fixture.nativeElement as HTMLElement;
    expect(element.textContent).toContain('Aucune donnée historique pour Tunis');
    expect(element.textContent).toContain('Ouvrir l’administration');

    element.querySelector<HTMLButtonElement>('.empty-history button')?.click();
    await settle(fixture);

    expect(api.getImports).toHaveBeenCalledWith(city.id, undefined, 0, 10);
    expect(element.textContent).toContain('Journal des imports');
  });

  it('charge la climatologie, les records et les indicateurs à la demande', async () => {
    const { fixture } = mount({ role: 'user', accountId: 'user-1', name: 'Amel' });
    await settle(fixture);

    const climateTab = [...(fixture.nativeElement as HTMLElement).querySelectorAll<HTMLButtonElement>('[role="tab"]')]
      .find((tab) => tab.textContent?.includes('Climat'));
    climateTab?.click();
    await settle(fixture);

    const period = defaultHistoryPeriod();
    expect(api.getClimateNormals).toHaveBeenCalledWith(city.id, period.from, period.to);
    expect(api.getRecords).toHaveBeenCalledWith(city.id);
    expect(api.getIndicators).toHaveBeenCalledWith(city.id, period.from, period.to);

    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('Normales mensuelles');
    expect(text).toContain('Janvier');
    expect(text).toContain('Records absolus');
    expect(text).toContain('45,1');
    expect(text).toContain('Indicateurs agro-climatiques');
    expect(text).toContain('Jours très chauds');
  });

  it('pagine les observations pour un utilisateur', async () => {
    api.getObservations.mockReturnValueOnce(of<PageResponse<ObservationDto>>({
      ...observationPage,
      totalPages: 2,
      first: true,
      last: false,
    }));
    const { fixture } = mount({ role: 'user', accountId: 'user-1', name: 'Amel' });
    await settle(fixture);

    const observationsTab = [...(fixture.nativeElement as HTMLElement).querySelectorAll<HTMLButtonElement>('[role="tab"]')]
      .find((tab) => tab.textContent?.includes('Observations'));
    observationsTab?.click();
    await settle(fixture);

    const period = defaultHistoryPeriod();
    expect(api.getObservations).toHaveBeenCalledWith(city.id, period.from, period.to, 0, 10);
    const element = fixture.nativeElement as HTMLElement;
    expect(element.textContent).toContain('Open-Meteo');
    expect(element.textContent).not.toContain('Nouvelle observation');

    const next = [...element.querySelectorAll<HTMLButtonElement>('.pagination button')]
      .find((button) => button.textContent?.includes('Suivant'));
    next?.click();
    await settle(fixture);
    expect(api.getObservations).toHaveBeenLastCalledWith(city.id, period.from, period.to, 1, 10);
  });

  it('compare deux périodes et la météo actuelle', async () => {
    const { fixture } = mount({ role: 'user', accountId: 'user-1', name: 'Amel' });
    await settle(fixture);

    const compareTab = [...(fixture.nativeElement as HTMLElement).querySelectorAll<HTMLButtonElement>('[role="tab"]')]
      .find((tab) => tab.textContent?.includes('Comparaison'));
    compareTab?.click();
    await settle(fixture);
    expect(api.getVsCurrent).toHaveBeenCalledWith(city.id);
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Plus chaud que la normale');

    const page = fixture.componentInstance as unknown as PageInternals;
    const firstPeriod = periodForPreset('30d');
    const secondPeriod = periodForPreset('1y');
    page.compareForm.setValue({
      periodAFrom: firstPeriod.from,
      periodATo: firstPeriod.to,
      periodBFrom: secondPeriod.from,
      periodBTo: secondPeriod.to,
    });
    page.compare();
    await settle(fixture);

    expect(api.comparePeriods).toHaveBeenCalledWith(
      city.id,
      firstPeriod.from,
      firstPeriod.to,
      secondPeriod.from,
      secondPeriod.to,
    );
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('Période B plus chaude et plus pluvieuse');
    expect(text).toContain('1,3');
  });

  it('réserve les outils d’administration aux administrateurs et importe sur Open-Meteo', async () => {
    const { fixture } = mount({ role: 'admin', accountId: 'admin-1', name: 'Lina' });
    await settle(fixture);

    const element = fixture.nativeElement as HTMLElement;
    const adminTab = [...element.querySelectorAll<HTMLButtonElement>('[role="tab"]')]
      .find((tab) => tab.textContent?.includes('Administration'));
    expect(adminTab).toBeTruthy();
    adminTab?.click();
    await settle(fixture);

    expect(api.getImports).toHaveBeenCalledWith(city.id, undefined, 0, 10);
    expect(element.textContent).toContain('Journal des imports');
    expect(element.textContent).toContain('31 jours importés depuis Open-Meteo');

    const page = fixture.componentInstance as unknown as PageInternals;
    const period = periodForPreset('30d');
    page.importForm.setValue({ dateDebut: period.from, dateFin: period.to });
    page.runImport();
    await settle(fixture);

    expect(api.importHistorical).toHaveBeenCalledWith({
      villeId: city.id,
      dateDebut: period.from,
      dateFin: period.to,
    });
    expect(element.textContent).toContain('31 jours importés depuis Open-Meteo');

    expect(api.getImports).toHaveBeenCalledTimes(2);
  });

  it('synchronise la météo MS3 et gère les observations côté administrateur', async () => {
    const { fixture } = mount({ role: 'admin', accountId: 'admin-1', name: 'Lina' });
    await settle(fixture);

    const element = fixture.nativeElement as HTMLElement;
    const adminTab = [...element.querySelectorAll<HTMLButtonElement>('[role="tab"]')]
      .find((tab) => tab.textContent?.includes('Administration'));
    adminTab?.click();
    await settle(fixture);

    const page = fixture.componentInstance as unknown as PageInternals;
    page.syncCurrent();
    expect(api.syncCurrent).toHaveBeenCalledWith(city.id);

    const modal = { close: vi.fn(), show: vi.fn() } as unknown as Modal;
    page.observationForm.setValue({
      dateObservation: toIsoDate(new Date()),
      tempMin: '10',
      tempMax: '18',
      tempMoy: '14',
      precipitationMm: '0',
      ventMaxKmh: '22',
      humiditePct: '70',
      source: 'MANUEL',
    });
    page.saveObservation(modal);
    expect(api.createObservation).toHaveBeenCalledWith({
      villeId: city.id,
      villeNom: city.name,
      dateObservation: toIsoDate(new Date()),
      tempMin: 10,
      tempMax: 18,
      tempMoy: 14,
      precipitationMm: 0,
      ventMaxKmh: 22,
      humiditePct: 70,
      source: 'MANUEL',
    });
    expect(modal.close).toHaveBeenCalled();

    page.openDeleteAll(modal, document.createElement('button'));
    page.confirmDeleteAll(modal);
    expect(api.deleteCityObservations).toHaveBeenCalledWith(city.id);

    await settle(fixture);
    expect(element.textContent).toContain('5 observation(s) supprimée(s) pour Tunis');
  });
});
