import { describe, it, expect, beforeEach, vi } from 'vitest';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { ParcelleForm } from './parcelle-form';
import { IrrigationApi } from './data/irrigation-api';
import { CITY_CATALOG } from '../locations/data/city-catalog';
import { of } from 'rxjs';

describe('ParcelleForm', () => {
  let component: ParcelleForm;
  let fixture: ComponentFixture<ParcelleForm>;
  let mockCityCatalog: any;
  let mockApi: any;

  beforeEach(async () => {
    mockCityCatalog = {
      search: vi.fn((query: string) => {
        if (query.length < 2) return of([]);
        return of([
          { id: 'tunis-centre', name: 'Tunis Centre', latitude: 36.8, longitude: 10.2, country: 'Tunisie', timezone: 'Africa/Tunis' },
          { id: 'tunis-medina', name: 'Tunis Medina', latitude: 36.81, longitude: 10.17, country: 'Tunisie', timezone: 'Africa/Tunis' },
        ]);
      }),
      find: vi.fn((id: string) => {
        if (id === 'tunis-centre') {
          return of({ id: 'tunis-centre', name: 'Tunis Centre', latitude: 36.8, longitude: 10.2, country: 'Tunisie', timezone: 'Africa/Tunis' });
        }
        return of(undefined);
      }),
    };

    mockApi = {
      createParcelle: vi.fn((request) => of({ id: 1, ...request })),
      updateParcelle: vi.fn((id, request) => of({ id, ...request })),
    };

    await TestBed.configureTestingModule({
      imports: [ParcelleForm],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: IrrigationApi, useValue: mockApi },
        {
          provide: CITY_CATALOG,
          useValue: mockCityCatalog,
        },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(ParcelleForm);
    component = fixture.componentInstance;
    
    // Fournir les inputs requis
    fixture.componentRef.setInput('cultures', [
      {
        id: 1,
        nom: 'Tomate',
        kcInitial: 0.6,
        kcMilieu: 1.15,
        kcFin: 0.8,
        dureeInitialeJ: 25,
        dureeDevJ: 35,
        dureeMilieuJ: 40,
        dureeFinJ: 20,
        profondeurRacinesM: 0.7,
        fractionStress: 0.4,
      },
    ]);
    
    fixture.detectChanges();
  });

  describe('Validation de la date de semis', () => {
    it('devrait accepter une date dans le passé', () => {
      const dateControl = component['form'].controls.dateSemis;
      const yesterday = new Date();
      yesterday.setDate(yesterday.getDate() - 1);
      const dateStr = yesterday.toISOString().split('T')[0];
      
      dateControl.setValue(dateStr);
      
      expect(dateControl.valid).toBe(true);
      expect(dateControl.errors).toBeNull();
    });

    it('devrait accepter la date d\'aujourd\'hui', () => {
      const dateControl = component['form'].controls.dateSemis;
      const today = new Date().toISOString().split('T')[0];
      
      dateControl.setValue(today);
      
      expect(dateControl.valid).toBe(true);
      expect(dateControl.errors).toBeNull();
    });

    it('devrait rejeter une date dans le futur', () => {
      const dateControl = component['form'].controls.dateSemis;
      const tomorrow = new Date();
      tomorrow.setDate(tomorrow.getDate() + 1);
      const dateStr = tomorrow.toISOString().split('T')[0];
      
      dateControl.setValue(dateStr);
      dateControl.markAsTouched();
      
      expect(dateControl.invalid).toBe(true);
      expect(dateControl.errors).toEqual({ futureDate: true });
    });

    it('devrait être requis', () => {
      const dateControl = component['form'].controls.dateSemis;
      
      dateControl.setValue('');
      
      expect(dateControl.invalid).toBe(true);
      expect(dateControl.errors).toEqual({ required: true });
    });
  });

  describe('Recherche de ville avec debounce', () => {
    it('ne devrait pas rechercher avec moins de 2 caractères', () => {
      const event = new Event('input');
      Object.defineProperty(event, 'target', { value: { value: 'T' }, writable: false });
      
      component['onCitySearchInput'](event);
      
      expect(component['citySearchResults']().length).toBe(0);
    });

    it('devrait initialiser la recherche avec 2 caractères ou plus', () => {
      const event = new Event('input');
      Object.defineProperty(event, 'target', { value: { value: 'Tu' }, writable: false });
      
      component['onCitySearchInput'](event);
      component['citySearchLoading'].set(false);
      
      expect(component['citySearchQuery']()).toBe('Tu');
    });

    it('devrait remplir les coordonnées quand une ville est sélectionnée', () => {
      const city = { 
        id: 'tunis-centre', 
        name: 'Tunis Centre', 
        latitude: 36.8, 
        longitude: 10.2, 
        country: 'Tunisie', 
        timezone: 'Africa/Tunis' 
      };
      
      component['selectCity'](city);
      
      expect(component['form'].controls.villeId.value).toBe('tunis-centre');
      expect(component['form'].controls.latitude.value).toBe(36.8);
      expect(component['form'].controls.longitude.value).toBe(10.2);
      expect(component['selectedCityName']()).toBe('Tunis Centre');
    });

    it('devrait envoyer villeNom lors de la soumission', () => {
      // Sélectionner une ville
      const city = { 
        id: 'tunis-centre', 
        name: 'Tunis Centre', 
        latitude: 36.8, 
        longitude: 10.2, 
        country: 'Tunisie', 
        timezone: 'Africa/Tunis' 
      };
      component['selectCity'](city);
      
      // Remplir le reste du formulaire
      component['form'].patchValue({
        nom: 'Ma Parcelle',
        cultureId: '1',
        surfaceHa: 2.5,
        dateSemis: '2024-01-15',
        typeSol: 'LIMONEUX',
        modeIrrigation: 'GOUTTE',
        debitPompeM3h: 50,
      });
      
      // Vérifier que selectedCityName contient le nom
      expect(component['selectedCityName']()).toBe('Tunis Centre');
      
      // Note: Pour tester l'envoi réel, il faudrait mocker IrrigationApi
      // et vérifier que createParcelle/updateParcelle reçoit villeNom
    });

    it('devrait réinitialiser les résultats après sélection', () => {
      const city = { 
        id: 'tunis-centre', 
        name: 'Tunis Centre', 
        latitude: 36.8, 
        longitude: 10.2, 
        country: 'Tunisie', 
        timezone: 'Africa/Tunis' 
      };
      
      component['citySearchResults'].set([city]);
      component['selectCity'](city);
      
      expect(component['citySearchResults']().length).toBe(0);
      expect(component['citySearchQuery']()).toBe('');
    });
  });

  describe('Mode édition', () => {
    it('devrait charger le nom de la ville en mode édition', (done) => {
      fixture.componentRef.setInput('parcelle', {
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
        dernierBilan: null,
      });
      fixture.detectChanges();
      
      setTimeout(() => {
        expect(mockCityCatalog.find).toHaveBeenCalledWith('tunis-centre');
        expect(component['selectedCityName']()).toBe('Tunis Centre');
        done();
      }, 100);
    });
  });

  describe('Validation du formulaire', () => {
    it('devrait invalider le formulaire si des champs requis sont vides', () => {
      expect(component['form'].valid).toBe(false);
    });

    it('devrait valider le formulaire avec toutes les données correctes', () => {
      component['form'].patchValue({
        nom: 'Ma Parcelle',
        villeId: 'tunis-centre',
        latitude: 36.8,
        longitude: 10.2,
        cultureId: '1',
        surfaceHa: 2.5,
        dateSemis: '2024-01-15',
        typeSol: 'LIMONEUX',
        modeIrrigation: 'GOUTTE',
        debitPompeM3h: 50,
      });
      
      expect(component['form'].valid).toBe(true);
    });

    it('devrait rejeter une surface négative', () => {
      component['form'].controls.surfaceHa.setValue(-1);
      
      expect(component['form'].controls.surfaceHa.invalid).toBe(true);
    });

    it('devrait rejeter un débit de pompe hors limites', () => {
      component['form'].controls.debitPompeM3h.setValue(600);
      
      expect(component['form'].controls.debitPompeM3h.invalid).toBe(true);
    });
  });

  describe('Envoi de villeNom', () => {
    it('devrait envoyer villeNom lors de la création d\'une parcelle', (done) => {
      // Sélectionner une ville
      const city = { 
        id: 'tunis-centre', 
        name: 'Tunis Centre', 
        latitude: 36.8, 
        longitude: 10.2, 
        country: 'Tunisie', 
        timezone: 'Africa/Tunis' 
      };
      component['selectCity'](city);
      
      // Remplir le formulaire
      component['form'].patchValue({
        nom: 'Ma Parcelle',
        cultureId: '1',
        surfaceHa: 2.5,
        dateSemis: '2024-01-15',
        typeSol: 'LIMONEUX',
        modeIrrigation: 'GOUTTE',
        debitPompeM3h: 50,
      });
      
      // Soumettre
      component['onSubmit']();
      
      // Vérifier que createParcelle a été appelé avec villeNom
      setTimeout(() => {
        expect(mockApi.createParcelle).toHaveBeenCalledWith(
          expect.objectContaining({
            villeId: 'tunis-centre',
            villeNom: 'Tunis Centre',
            latitude: 36.8,
            longitude: 10.2,
          })
        );
        done();
      }, 50);
    });

    it('devrait envoyer villeNom lors de la modification d\'une parcelle', (done) => {
      // Mettre en mode édition
      fixture.componentRef.setInput('parcelle', {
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
        dernierBilan: null,
      });
      fixture.detectChanges();
      
      // Attendre que le nom de la ville soit chargé
      setTimeout(() => {
        // Soumettre
        component['onSubmit']();
        
        setTimeout(() => {
          expect(mockApi.updateParcelle).toHaveBeenCalledWith(
            1,
            expect.objectContaining({
              villeId: 'tunis-centre',
              villeNom: 'Tunis Centre',
            })
          );
          done();
        }, 50);
      }, 150);
    });
  });
});
