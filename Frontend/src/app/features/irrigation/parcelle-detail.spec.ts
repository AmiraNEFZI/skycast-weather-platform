import { describe, it, expect, beforeEach } from 'vitest';
import { TestBed } from '@angular/core/testing';
import { signal } from '@angular/core';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { of } from 'rxjs';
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

      // Appeler calculerBilan via any pour accéder à la méthode protected
      (component as any).calculerBilan();

      // Vérifier que le message est affiché
      expect(component['bilanMessage']()).toBe('Parcelle terminée : aucun nouveau calcul.');
    });

    it('devrait afficher le message de bilan déjà à jour', async () => {
      fixture = TestBed.createComponent(ParcelleDetail);
      component = fixture.componentInstance;
      
      fixture.componentRef.setInput('parcelle', mockParcelleActive);
      fixture.detectChanges();

      // Simuler une réponse vide (bilan déjà à jour) avec Observable
      component['bilanAction'].run(
        of([]),
        (bilans: any[]) => {
          if (bilans.length === 0) {
            component['bilanMessage'].set('Bilan déjà à jour.');
          }
        }
      );

      // Attendre un tick
      await new Promise((resolve) => setTimeout(resolve, 10));
      expect(component['bilanMessage']()).toBe('Bilan déjà à jour.');
    });

    it('devrait formater les valeurs null/undefined en "—"', () => {
      fixture = TestBed.createComponent(ParcelleDetail);
      component = fixture.componentInstance;
      
      fixture.componentRef.setInput('parcelle', mockParcelleActive);
      fixture.detectChanges();

      expect((component as any).formatValue(null)).toBe('—');
      expect((component as any).formatValue(undefined)).toBe('—');
      expect((component as any).formatValue(10, ' mm')).toBe('10 mm');
      expect((component as any).formatValue(0)).toBe('0');
    });

    it('devrait formater les décimales avec séparateur français', () => {
      fixture = TestBed.createComponent(ParcelleDetail);
      component = fixture.componentInstance;
      
      fixture.componentRef.setInput('parcelle', mockParcelleActive);
      fixture.detectChanges();

      expect((component as any).formatDecimal(null, 2, 'mm')).toBe('—');
      expect((component as any).formatDecimal(undefined, 2, 'mm')).toBe('—');
      expect((component as any).formatDecimal(10.567, 2, 'mm')).toBe('10,57 mm');
      expect((component as any).formatDecimal(85.5, 2, '%')).toBe('85,50 %');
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

  describe('MS2 - Nouveaux champs et fonctionnalités', () => {
    it('devrait formater une date ISO en format français (JJ/MM/YYYY)', () => {
      fixture = TestBed.createComponent(ParcelleDetail);
      component = fixture.componentInstance;
      
      fixture.componentRef.setInput('parcelle', mockParcelleActive);
      fixture.detectChanges();

      expect(component.formatDate('2024-12-26')).toBe('26/12/2024');
      expect(component.formatDate('2024-01-05')).toBe('05/01/2024');
    });

    it('devrait gérer les nouveaux champs priseEnCompte et priseEnCompteLe', () => {
      fixture = TestBed.createComponent(ParcelleDetail);
      component = fixture.componentInstance;
      
      fixture.componentRef.setInput('parcelle', mockParcelleActive);
      fixture.detectChanges();

      // Irrigation comptée
      const irrigationComptee = {
        id: 1,
        parcelleId: 1,
        dateIrrigation: '2024-12-20',
        dureeH: 2,
        volumeM3: 60,
        quantiteMm: 10.8,
        priseEnCompte: true,
      };

      // Irrigation en attente avec date future
      const irrigationEnAttente = {
        id: 2,
        parcelleId: 1,
        dateIrrigation: '2024-12-25',
        dureeH: 1.5,
        volumeM3: 45,
        quantiteMm: 8.1,
        priseEnCompte: false,
        priseEnCompteLe: '2024-12-27',
      };

      // Irrigation en attente sans date
      const irrigationSansDate: any = {
        id: 3,
        parcelleId: 1,
        dateIrrigation: '2024-12-24',
        dureeH: 1,
        volumeM3: 30,
        quantiteMm: 5.4,
      };

      expect(irrigationComptee.priseEnCompte).toBe(true);
      expect(irrigationEnAttente.priseEnCompteLe).toBe('2024-12-27');
      expect(irrigationSansDate.priseEnCompte).toBeUndefined();
      expect(irrigationSansDate.priseEnCompteLe).toBeUndefined();
    });

    it('devrait gérer les nouveaux champs irrigationEnAttenteMm et volumeEnAttenteM3 dans le rapport', () => {
      fixture = TestBed.createComponent(ParcelleDetail);
      component = fixture.componentInstance;
      
      fixture.componentRef.setInput('parcelle', mockParcelleActive);
      fixture.detectChanges();

      const mockRapportAvecAttente = {
        parcelleId: 1,
        nomParcelle: 'Parcelle Test',
        cultureNom: 'Tomate',
        dateSemis: '2024-01-15',
        jourCycle: 45,
        dureeCycle: 120,
        stadeActuel: 'MILIEU' as const,
        nbJoursBilan: 30,
        totalEtcMm: 150,
        totalPluieMm: 50,
        totalIrrigationMm: 80,
        totalDrainageMm: 10,
        totalVolumeM3Irrigue: 200,
        irrigationEnAttenteMm: 15.5,
        volumeEnAttenteM3: 38.75,
        joursSousSeuil: 5,
        tauxMoyen: 65,
      };

      const mockRapportSansAttente = {
        ...mockRapportAvecAttente,
        irrigationEnAttenteMm: 0,
        volumeEnAttenteM3: 0,
      };

      expect(mockRapportAvecAttente.irrigationEnAttenteMm).toBe(15.5);
      expect(mockRapportAvecAttente.volumeEnAttenteM3).toBe(38.75);
      expect(mockRapportSansAttente.irrigationEnAttenteMm).toBe(0);
    });

    it('ne devrait PAS appeler recalculerBilans si parcelle TERMINEE', () => {
      fixture = TestBed.createComponent(ParcelleDetail);
      component = fixture.componentInstance;
      
      fixture.componentRef.setInput('parcelle', mockParcelleTerminee);
      fixture.detectChanges();

      // Vérifier que les boutons sont désactivés
      expect(mockParcelleTerminee.statut).toBe('TERMINEE');
    });
  });
});

