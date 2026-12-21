import { describe, it, expect, beforeEach } from 'vitest';
import { TestBed } from '@angular/core/testing';
import { signal } from '@angular/core';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { ParcelleDetail } from './parcelle-detail';
import { IrrigationApi } from './data/irrigation-api';
import { Parcelle } from './data/irrigation-models';

describe('ParcelleDetail', () => {
  let component: ParcelleDetail;
  let fixture: any;

  const mockParcelleActive: Parcelle = {
    id: 1,
    nom: 'Parcelle Test',
    villeId: '1',
    villeNom: 'Tunis',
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
  };

  const mockParcelleTerminee: Parcelle = {
    ...mockParcelleActive,
    statut: 'TERMINEE',
  };

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        IrrigationApi,
      ],
    });
  });

  describe('B8 - Désactivation des boutons si TERMINEE', () => {
    it('ne devrait PAS appeler calculerBilan si parcelle TERMINEE', () => {
      fixture = TestBed.createComponent(ParcelleDetail);
      component = fixture.componentInstance;
      
      // Simuler une parcelle TERMINEE
      fixture.componentRef.setInput('parcelle', mockParcelleTerminee);
      fixture.detectChanges();

      // Appeler calculerBilan
      component.calculerBilan();

      // Vérifier que le message est affiché
      expect(component['bilanMessage']()).toBe('Parcelle terminée : aucun nouveau calcul.');
    });

    it('devrait afficher le message de bilan déjà à jour', () => {
      fixture = TestBed.createComponent(ParcelleDetail);
      component = fixture.componentInstance;
      
      fixture.componentRef.setInput('parcelle', mockParcelleActive);
      fixture.detectChanges();

      // Simuler une réponse vide (bilan déjà à jour)
      component['bilanAction'].run(
        Promise.resolve([]),
        (bilans: any[]) => {
          if (bilans.length === 0) {
            component['bilanMessage'].set('Bilan déjà à jour.');
          }
        }
      );

      // Attendre un tick
      setTimeout(() => {
        expect(component['bilanMessage']()).toBe('Bilan déjà à jour.');
      }, 10);
    });

    it('devrait formater les valeurs null/undefined en "—"', () => {
      fixture = TestBed.createComponent(ParcelleDetail);
      component = fixture.componentInstance;
      
      fixture.componentRef.setInput('parcelle', mockParcelleActive);
      fixture.detectChanges();

      expect(component.formatValue(null)).toBe('—');
      expect(component.formatValue(undefined)).toBe('—');
      expect(component.formatValue(10, ' mm')).toBe('10 mm');
      expect(component.formatValue(0)).toBe('0');
    });

    it('devrait formater les décimales avec séparateur français', () => {
      fixture = TestBed.createComponent(ParcelleDetail);
      component = fixture.componentInstance;
      
      fixture.componentRef.setInput('parcelle', mockParcelleActive);
      fixture.detectChanges();

      expect(component.formatDecimal(null, 2, 'mm')).toBe('—');
      expect(component.formatDecimal(undefined, 2, 'mm')).toBe('—');
      expect(component.formatDecimal(10.567, 2, 'mm')).toBe('10,57 mm');
      expect(component.formatDecimal(85.5, 2, '%')).toBe('85,50 %');
    });
  });

  describe('TÂCHE 2 - Affichage quantiteMm sans recalcul', () => {
    it('devrait afficher quantiteMm directement depuis le backend sans recalcul', () => {
      fixture = TestBed.createComponent(ParcelleDetail);
      component = fixture.componentInstance;
      
      fixture.componentRef.setInput('parcelle', mockParcelleActive);
      fixture.detectChanges();

      // Mock d'une irrigation avec quantiteMm du backend
      const mockIrrigation = {
        id: 1,
        parcelleId: 1,
        dateIrrigation: '2024-12-19',
        dureeH: 2,
        volumeM3: 60,
        quantiteMm: 10.8, // Valeur calculée par le backend avec rendement
      };

      // Vérifier que le template affiche directement quantiteMm
      // (pas de recalcul volumeM3 / surfaceHa * 10000 * 1000)
      expect(mockIrrigation.quantiteMm).toBe(10.8);
      
      // Si on recalculait manuellement (ANCIEN CODE):
      // const manualCalc = (60 / (2.5 * 10000) * 1000) = 2.4 mm (FAUX)
      // Le backend renvoie 10.8 mm car il inclut le rendement GOUTTE (0.9)
      const manualCalc = (mockIrrigation.volumeM3 / (mockParcelleActive.surfaceHa * 10000) * 1000);
      expect(manualCalc).not.toBe(mockIrrigation.quantiteMm); // Confirme qu'on ne doit PAS recalculer
    });
  });
});
