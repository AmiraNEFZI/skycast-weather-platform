import { describe, it, expect, beforeEach } from 'vitest';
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

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ParcelleForm],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        IrrigationApi,
        {
          provide: CITY_CATALOG,
          useValue: {
            search: () => of([
              { id: '1', name: 'Tunis', latitude: 36.8, longitude: 10.2, country: 'Tunisie', timezone: 'Africa/Tunis' },
            ]),
          },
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

  describe('Auto-remplissage des coordonnées', () => {
    it('devrait remplir latitude et longitude quand une ville est sélectionnée', () => {
      component['form'].controls.villeId.setValue('1');
      component['onCityChange']();
      
      expect(component['form'].controls.latitude.value).toBe(36.8);
      expect(component['form'].controls.longitude.value).toBe(10.2);
    });
  });

  describe('Validation du formulaire', () => {
    it('devrait invalider le formulaire si des champs requis sont vides', () => {
      expect(component['form'].valid).toBe(false);
    });

    it('devrait valider le formulaire avec toutes les données correctes', () => {
      component['form'].patchValue({
        nom: 'Ma Parcelle',
        villeId: '1',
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
});
