import { describe, it, expect, beforeEach, afterEach } from 'vitest';
import { TestBed } from '@angular/core/testing';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideHttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { API_BASE_URL } from '../../../core/config/api-config';
import { IrrigationApi } from './irrigation-api';
import { IrrigationRequest, AdminParcelle } from './irrigation-models';

describe('IrrigationApi', () => {
  let service: IrrigationApi;
  let httpMock: HttpTestingController;
  const baseUrl = `${API_BASE_URL}/api/irrigation`;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        IrrigationApi,
      ],
    });
    service = TestBed.inject(IrrigationApi);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  describe('updateIrrigation', () => {
    it('devrait faire un PUT sur /parcelles/{id}/irrigations/{irrigationId}', () => {
      const parcelleId = 1;
      const irrigationId = 5;
      const request: IrrigationRequest = {
        dateIrrigation: '2024-12-15',
        dureeH: 2.5,
      };
      const mockResponse = {
        id: irrigationId,
        parcelleId,
        dateIrrigation: '2024-12-15',
        dureeH: 2.5,
        volumeM3: 50,
      };

      service.updateIrrigation(parcelleId, irrigationId, request).subscribe((response) => {
        expect(response).toEqual(mockResponse);
      });

      const req = httpMock.expectOne(`${baseUrl}/parcelles/${parcelleId}/irrigations/${irrigationId}`);
      expect(req.request.method).toBe('PUT');
      expect(req.request.body).toEqual(request);
      req.flush(mockResponse);
    });
  });

  describe('getAdminParcelles', () => {
    it('devrait faire un GET sur /admin/parcelles sans paramètres', () => {
      const mockParcelles: AdminParcelle[] = [
        {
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
          userId: 'user-123',
          proprietaireNom: 'Agriculteur Test',
        },
      ];

      service.getAdminParcelles().subscribe((parcelles) => {
        expect(parcelles).toEqual(mockParcelles);
      });

      const req = httpMock.expectOne(`${baseUrl}/admin/parcelles`);
      expect(req.request.method).toBe('GET');
      expect(req.request.params.keys().length).toBe(0);
      req.flush(mockParcelles);
    });

    it('devrait faire un GET sur /admin/parcelles avec villeId et statut', () => {
      const villeId = '1';
      const statut = 'ACTIVE';
      const mockParcelles: AdminParcelle[] = [];

      service.getAdminParcelles(villeId, statut).subscribe((parcelles) => {
        expect(parcelles).toEqual(mockParcelles);
      });

      const req = httpMock.expectOne(`${baseUrl}/admin/parcelles?villeId=${villeId}&statut=${statut}`);
      expect(req.request.method).toBe('GET');
      expect(req.request.params.get('villeId')).toBe(villeId);
      expect(req.request.params.get('statut')).toBe(statut);
      req.flush(mockParcelles);
    });
  });

  describe('calculerBilan', () => {
    it('devrait retourner une liste de bilans (B8 - conversion liste)', () => {
      const parcelleId = 1;
      const mockBilans = [
        {
          id: 10,
          parcelleId: 1,
          dateBilan: '2024-12-20',
          stade: 'MILIEU',
          kc: 1.1,
          etcMm: 5.5,
          pluieMm: 0,
          irrigationMm: 12,
          drainageMm: 0,
          reserveMm: 85,
          tauxRemplissage: 56.7,
          autonomieJours: 15,
        },
      ];

      service.calculerBilan(parcelleId).subscribe((bilans) => {
        expect(Array.isArray(bilans)).toBe(true);
        expect(bilans).toEqual(mockBilans);
      });

      const req = httpMock.expectOne(`${baseUrl}/parcelles/${parcelleId}/bilans/calculer`);
      expect(req.request.method).toBe('POST');
      req.flush(mockBilans);
    });

    it('devrait gérer une réponse vide (bilan déjà à jour)', () => {
      const parcelleId = 1;

      service.calculerBilan(parcelleId).subscribe((bilans) => {
        expect(bilans).toEqual([]);
      });

      const req = httpMock.expectOne(`${baseUrl}/parcelles/${parcelleId}/bilans/calculer`);
      req.flush([]);
    });
  });

  describe('getDernierBilan', () => {
    it('devrait retourner le dernier bilan (B8 - état vide après 404)', () => {
      const parcelleId = 1;
      const mockBilan = {
        id: 10,
        parcelleId: 1,
        dateBilan: '2024-12-20',
        stade: 'MILIEU',
        kc: 1.1,
        etcMm: 5.5,
        pluieMm: 0,
        irrigationMm: 12,
        drainageMm: 0,
        reserveMm: 85,
        tauxRemplissage: 56.7,
        autonomieJours: 15,
      };

      service.getDernierBilan(parcelleId).subscribe((bilan) => {
        expect(bilan).toEqual(mockBilan);
      });

      const req = httpMock.expectOne(`${baseUrl}/parcelles/${parcelleId}/bilans/dernier`);
      expect(req.request.method).toBe('GET');
      req.flush(mockBilan);
    });
  });

  describe('recalculerBilans (MS2)', () => {
    it('devrait faire un POST sur /parcelles/{id}/bilans/recalculer', () => {
      const parcelleId = 1;
      const mockResponse = {
        message: 'Bilans recalculés avec succès',
        nbBilansRecalcules: 30,
      };

      service.recalculerBilans(parcelleId).subscribe((response) => {
        expect(response.message).toBe('Bilans recalculés avec succès');
        expect(response.nbBilansRecalcules).toBe(30);
      });

      const req = httpMock.expectOne(`${baseUrl}/parcelles/${parcelleId}/bilans/recalculer`);
      expect(req.request.method).toBe('POST');
      expect(req.request.body).toEqual({});
      req.flush(mockResponse);
    });

    it('devrait gérer une erreur 503 (service météo indisponible)', async () => {
      const parcelleId = 1;

      const request = firstValueFrom(service.recalculerBilans(parcelleId));
      const assertion = expect(request).rejects.toMatchObject({
        status: 503,
        message: 'Service momentanément indisponible.',
      });

      const req = httpMock.expectOne(`${baseUrl}/parcelles/${parcelleId}/bilans/recalculer`);
      req.flush(
        { message: 'Service météo indisponible, réessayez plus tard' },
        { status: 503, statusText: 'Service Unavailable' }
      );

      await assertion;
    });
  });
});
