import { describe, it, expect, beforeEach } from 'vitest';
import { TestBed } from '@angular/core/testing';
import { firstValueFrom } from 'rxjs';
import { AdminMock } from './admin-mock';
import { DEMO_CONFIG, LOCAL_DEMO_CONFIG } from '../config/demo-config';
import { PrivateAccess } from './private-access';
import { MockSessionProvider, SESSION } from './session-provider';

describe('AdminMock', () => {
  let service: AdminMock;

  beforeEach(() => {
    sessionStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        AdminMock,
        PrivateAccess,
        { provide: DEMO_CONFIG, useValue: { ...LOCAL_DEMO_CONFIG, responseDelayMs: 0 } },
        { provide: SESSION, useExisting: MockSessionProvider },
      ],
    });
    TestBed.inject(MockSessionProvider).select('admin');
    service = TestBed.inject(AdminMock);
  });

  describe('refresh', () => {
    it('devrait incrémenter la version (revision)', () => {
      const initialRevision = service.revision();
      
      service.refresh();
      
      expect(service.revision()).toBe(initialRevision + 1);
    });

    it('devrait incrémenter la version plusieurs fois', () => {
      const initialRevision = service.revision();
      
      service.refresh();
      service.refresh();
      service.refresh();
      
      expect(service.revision()).toBe(initialRevision + 3);
    });
  });

  describe('write', () => {
    it('devrait incrémenter la version après une écriture', async () => {
      const initialRevision = service.revision();

      const result = await firstValueFrom(service.write(() => 'test-result'));

      expect(result).toBe('test-result');
      expect(service.revision()).toBe(initialRevision + 1);
    });
  });
});
