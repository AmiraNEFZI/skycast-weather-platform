import { TestBed } from '@angular/core/testing';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideHttpClient } from '@angular/common/http';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { API_BASE_URL } from '../../../core/config/api-config';
import { AlertRuleRequest, AlertRulesApi } from './alert-rules-api';

describe('AlertRulesApi', () => {
  let api: AlertRulesApi;
  let http: HttpTestingController;
  const baseUrl = `${API_BASE_URL}/api/alertes/regles`;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    api = TestBed.inject(AlertRulesApi);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('lists the authenticated user’s rules', () => {
    const rows = [{
      id: 'rule-1', createurId: 'owner-1', localisationId: 12,
      mesure: 'PROBABILITE_PLUIE', operateur: 'SUPERIEUR_OU_EGAL', seuil: 60,
      unite: 'POURCENT', active: true,
    }] as const;
    let result: unknown;
    api.lister().subscribe((value) => result = value);
    const request = http.expectOne(baseUrl);
    expect(request.request.method).toBe('GET');
    request.flush(rows);
    expect(result).toEqual(rows);
  });

  it('creates a rule using only the fields accepted from the frontend', () => {
    const body: AlertRuleRequest = {
      localisationId: 12, mesure: 'AQI', operateur: 'SUPERIEUR', seuil: 100, active: true,
    };
    api.creer(body).subscribe();
    const request = http.expectOne(baseUrl);
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual(body);
    expect(request.request.body.createurId).toBeUndefined();
    request.flush({ id: 'rule-2', createurId: 'from-jwt', ...body, unite: 'INDICE' });
  });

  it('updates a rule with PUT', () => {
    const body: AlertRuleRequest = {
      localisationId: 3, mesure: 'TEMPERATURE', operateur: 'INFERIEUR', seuil: -2, active: true,
    };
    api.modifier('rule/3', body).subscribe();
    const request = http.expectOne(`${baseUrl}/rule%2F3`);
    expect(request.request.method).toBe('PUT');
    expect(request.request.body).toEqual(body);
    request.flush({ id: 'rule/3', createurId: 'owner-1', ...body, unite: 'CELSIUS' });
  });

  it('changes only the activation flag', () => {
    api.changerActivation('rule-1', false).subscribe();
    const request = http.expectOne(`${baseUrl}/rule-1/activation?active=false`);
    expect(request.request.method).toBe('PATCH');
    request.flush({ id: 'rule-1', createurId: 'owner-1', localisationId: 12, mesure: 'UV', operateur: 'SUPERIEUR', seuil: 8, unite: 'INDICE', active: false });
  });

  it('deletes a rule', () => {
    api.supprimer('rule-1').subscribe();
    const request = http.expectOne(`${baseUrl}/rule-1`);
    expect(request.request.method).toBe('DELETE');
    request.flush(null);
  });
});
