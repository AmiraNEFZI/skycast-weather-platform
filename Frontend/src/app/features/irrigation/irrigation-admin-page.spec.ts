import { describe, it, expect, beforeEach } from 'vitest';
import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { of } from 'rxjs';
import { IrrigationAdminPage } from './irrigation-admin-page';
import { IrrigationApi } from './data/irrigation-api';
import { AdminParcelle } from './data/irrigation-models';
import { CITY_CATALOG } from '../locations/data/city-catalog';

describe('IrrigationAdminPage', () => {
  let component: IrrigationAdminPage;
  let fixture: any;
  let mockApi: any;

  const mockParcelleAvecNom: AdminParcelle = {
    id: 1,
    nom: 'Parcelle Test',
    villeId: 'tunis-centre',
    villeNom: 'Tunis Centre',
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
    };

    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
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
    it('devrait afficher proprietaireNom si disponible', (done) => {
      // Attendre que les données se chargent
      setTimeout(() => {
        const config = component['parcellesConfig']();
        config.load().subscribe((rows) => {
          const row1 = rows.find(r => r.id === '1');
          expect(row1?.cells['agriculteur']).toBe('Mohamed Ben Ali');
          done();
        });
      }, 100);
    });

    it('devrait afficher "Agriculteur" + 8 premiers caractères de userId si proprietaireNom est null', (done) => {
      setTimeout(() => {
        const config = component['parcellesConfig']();
        config.load().subscribe((rows) => {
          const row2 = rows.find(r => r.id === '2');
          expect(row2?.cells['agriculteur']).toBe('Agriculteur a1234567');
          done();
        });
      }, 100);
    });

    it('devrait formater le dernier bilan correctement', (done) => {
      setTimeout(() => {
        const config = component['parcellesConfig']();
        config.load().subscribe((rows) => {
          const row1 = rows.find(r => r.id === '1');
          const bilanInfo = row1?.cells['dernierBilanInfo'] as string;
          
          // Vérifie le format : "57 % · réserve 85,5 mm · 19/12/2024"
          expect(bilanInfo).toContain('57 %');
          expect(bilanInfo).toContain('réserve 85.5 mm');
          expect(bilanInfo).toContain('19/12/2024');
          done();
        });
      }, 100);
    });

    it('devrait afficher "Aucun bilan" si dernierBilan est null', (done) => {
      const parcelleAvecBilanNull = { ...mockParcelleSansNom, dernierBilan: null };
      mockApi.getAdminParcelles = () => of([parcelleAvecBilanNull]);
      
      fixture = TestBed.createComponent(IrrigationAdminPage);
      component = fixture.componentInstance;
      fixture.detectChanges();

      setTimeout(() => {
        const config = component['parcellesConfig']();
        config.load().subscribe((rows) => {
          const row = rows.find(r => r.id === '2');
          expect(row?.cells['dernierBilanInfo']).toBe('Aucun bilan');
          done();
        });
      }, 100);
    });
  });
});
