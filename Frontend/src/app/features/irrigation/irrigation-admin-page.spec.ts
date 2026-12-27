import { describe, it, expect, beforeEach, vi } from 'vitest';
import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { of, firstValueFrom } from 'rxjs';
import { IrrigationAdminPage } from './irrigation-admin-page';
import { IrrigationApi } from './data/irrigation-api';
import { AdminParcelle } from './data/irrigation-models';
import { CITY_CATALOG } from '../locations/data/city-catalog';
import { LocationApi } from '../locations/data/location-api';
import type { CityDto } from '../locations/data/location-models';
import { DEMO_CONFIG, LOCAL_DEMO_CONFIG } from '../../core/config/demo-config';
import { MockSessionProvider, SESSION } from '../../core/session/session-provider';

describe('IrrigationAdminPage', () => {
  let component: IrrigationAdminPage;
  let fixture: any;
  let mockApi: any;

  const mockParcelleAvecNom: AdminParcelle = {
    id: 1,
    nom: 'Parcelle Test',
    villeId: 'tunis-centre',
    latitude: 36.8,
    longitude: 10.2,
    cultureId: 1,
    cultureNom: 'Tomate',
    surfaceHa: 2.5,
    dateSemis: '2024-01-15',
    typeSol: 'LIMONEUX',
    modeIrrigation: 'GOUTTE',
    debitPompeM3h: 50,
    reserveUtileMm: 150,
    seuilMm: 50,
    statut: 'ACTIVE',
    stade: 'MILIEU',
    jourCycle: 45,
    dureeCycle: 120,
    dernierBilan: {
      id: 10,
      parcelleId: 1,
      dateBilan: '2024-12-19',
      stade: 'MILIEU',
      et0Mm: 3.5,
      kc: 1.1,
      etcMm: 3.85,
      pluieMm: 0,
      irrigationMm: 10,
      drainageMm: 0,
      reserveMm: 85.5,
      tauxRemplissage: 57,
      autonomieJours: 15,
    },
    userId: 'b73330f4-224a-4567-89ab-cdef01234567',
    proprietaireNom: 'Mohamed Ben Ali',
  };

  const mockParcelleSansNom: AdminParcelle = {
    ...mockParcelleAvecNom,
    id: 2,
    proprietaireNom: null,
    userId: 'a1234567-89ab-cdef-0123-456789abcdef',
  };

  beforeEach(() => {
    mockApi = {
      getAdminParcelles: () => of([mockParcelleAvecNom, mockParcelleSansNom]),
      getCultures: () => of([]),
      getRestrictions: () => of([]),
      getStats: () => of({ parcellesActives: 2, villesConcernees: 1, parcellesSousSeuil: 0 }),
      createRestriction: vi.fn(() => of({})),
    };

    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: DEMO_CONFIG, useValue: { ...LOCAL_DEMO_CONFIG, responseDelayMs: 0 } },
        { provide: SESSION, useExisting: MockSessionProvider },
        { provide: IrrigationApi, useValue: mockApi },
        {
          provide: CITY_CATALOG,
          useValue: {
            search: () => of([
              { id: 'tunis-centre', name: 'Tunis Centre', latitude: 36.8, longitude: 10.2 },
            ]),
          },
        },
      ],
    });

    fixture = TestBed.createComponent(IrrigationAdminPage);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  describe('TÂCHE 3 - Repli du nom de l\'agriculteur', () => {
    it('devrait afficher proprietaireNom si disponible', async () => {
      // Attendre que les données se chargent
      await new Promise(resolve => setTimeout(resolve, 100));
      const config = component['parcellesConfig']();
      const rows = await firstValueFrom(config.load());
      const row1 = rows.find(r => r.id === '1');
      expect(row1?.cells['agriculteur']).toBe('Mohamed Ben Ali');
    });

    it('devrait afficher "Agriculteur" + 8 premiers caractères de userId si proprietaireNom est null', async () => {
      await new Promise(resolve => setTimeout(resolve, 100));
      const config = component['parcellesConfig']();
      const rows = await firstValueFrom(config.load());
      const row2 = rows.find(r => r.id === '2');
      expect(row2?.cells['agriculteur']).toBe('Agriculteur a1234567');
    });

    it('devrait formater le dernier bilan correctement', async () => {
      await new Promise(resolve => setTimeout(resolve, 100));
      const config = component['parcellesConfig']();
      const rows = await firstValueFrom(config.load());
      const row1 = rows.find(r => r.id === '1');
      const bilanInfo = row1?.cells['dernierBilanInfo'] as string;
      
      // Vérifie le format : "57 % · réserve 85,5 mm · 19/12/2024"
      expect(bilanInfo).toContain('57 %');
      expect(bilanInfo).toContain('réserve 85.5 mm');
      expect(bilanInfo).toContain('19/12/2024');
    });

    it('devrait afficher "Aucun bilan" si dernierBilan est null', async () => {
      const parcelleAvecBilanNull = { ...mockParcelleSansNom, dernierBilan: null };
      mockApi.getAdminParcelles = () => of([parcelleAvecBilanNull]);
      
      fixture = TestBed.createComponent(IrrigationAdminPage);
      component = fixture.componentInstance;
      fixture.detectChanges();

      await new Promise(resolve => setTimeout(resolve, 100));
      const config = component['parcellesConfig']();
      const rows = await firstValueFrom(config.load());
      const row = rows.find(r => r.id === '2');
      expect(row?.cells['dernierBilanInfo']).toBe('Aucun bilan');
    });
  });

  it('charge toutes les pages de MS1 et transmet le nom de la ville à la sauvegarde', async () => {
    const city = (id: number, name: string): CityDto => ({
      id,
      villeId: name.toLowerCase(),
      name,
      latitude: 0,
      longitude: 0,
      countryId: 1,
      countryCode: 'TN',
      country: 'Tunisie',
      timezoneId: 1,
      timezone: 'Africa/Tunis',
      openMeteoId: null,
    });
    const listCities = vi.spyOn(component['locationApi'], 'listCities')
      .mockImplementation((_name, page = 0, size = 100) => of({
        content: page === 0 ? [city(12, 'Sfax')] : [city(13, 'Gabès')],
        page,
        size,
        totalElements: 2,
        totalPages: 2,
      }));
    Object.defineProperty(component, 'locationsBackend', { value: 'api' });
    component['cities'].retry();
    await fixture.whenStable();

    expect(listCities).toHaveBeenNthCalledWith(1, undefined, 0, 100);
    expect(listCities).toHaveBeenNthCalledWith(2, undefined, 1, 100);
    expect(component['cityChoices']()).toEqual([
      { value: '12', label: 'Sfax' },
      { value: '13', label: 'Gabès' },
    ]);

    const config = component['restrictionsConfig']();
    await firstValueFrom(config.save!({
      villeId: '13',
      dateDebut: '2026-01-01',
      dateFin: '2026-01-02',
      motif: 'Test',
    }));

    expect(mockApi.createRestriction).toHaveBeenCalledWith({
      villeId: '13',
      villeNom: 'Gabès',
      dateDebut: '2026-01-01',
      dateFin: '2026-01-02',
      motif: 'Test',
    });
  });
});
