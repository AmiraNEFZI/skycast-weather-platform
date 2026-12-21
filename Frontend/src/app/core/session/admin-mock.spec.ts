import { describe, it, expect, beforeEach } from 'vitest';
import { TestBed } from '@angular/core/testing';
import { AdminMock } from './admin-mock';
import { DEMO_CONFIG } from '../config/demo-config';
import { PrivateAccess } from './private-access';

describe('AdminMock', () => {
  let service: AdminMock;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        AdminMock,
        PrivateAccess,
        { provide: DEMO_CONFIG, useValue: { responseDelayMs: 0 } },
      ],
    });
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
    it('devrait incrémenter la version après une écriture', (done) => {
      const initialRevision = service.revision();
      
      service.write(() => 'test-result').subscribe(() => {
        expect(service.revision()).toBe(initialRevision + 1);
        done();
      });
    });
  });
});
