import { describe, it, expect, beforeEach, vi } from 'vitest';
import { TestBed } from '@angular/core/testing';
import { Component, signal } from '@angular/core';
import { of, delay, throwError } from 'rxjs';
import { FormAction } from './form-action';
import { ApiError } from '../../core/auth/api-error';

describe('FormAction', () => {
  let formAction: FormAction;

  beforeEach(() => {
    TestBed.configureTestingModule({});
    
    // Créer un composant temporaire pour injecter FormAction
    @Component({ template: '' })
    class TestComponent {
      action = new FormAction();
    }
    
    const fixture = TestBed.createComponent(TestComponent);
    formAction = fixture.componentInstance.action;
  });

  describe('Anti double envoi', () => {
    it('devrait ignorer le deuxième appel si le premier est en cours (garde anti double envoi)', (done) => {
      const successCallback = vi.fn();
      
      // Premier appel : observable qui prend 100ms
      const request1 = of('result1').pipe(delay(100));
      formAction.run(request1, successCallback);
      
      expect(formAction.busy()).toBe(true);
      
      // Deuxième appel immédiat : devrait être ignoré
      const request2 = of('result2');
      formAction.run(request2, successCallback);
      
      // Attendre que le premier appel se termine
      setTimeout(() => {
        // Le callback ne devrait avoir été appelé qu'une seule fois (premier appel)
        expect(successCallback).toHaveBeenCalledTimes(1);
        expect(successCallback).toHaveBeenCalledWith('result1');
        expect(formAction.busy()).toBe(false);
        done();
      }, 150);
    });

    it('devrait permettre un nouvel appel après la fin du premier', (done) => {
      const successCallback = vi.fn();
      
      // Premier appel
      const request1 = of('result1');
      formAction.run(request1, successCallback);
      
      // Attendre la fin du premier appel
      setTimeout(() => {
        expect(formAction.busy()).toBe(false);
        
        // Deuxième appel : devrait être autorisé
        const request2 = of('result2');
        formAction.run(request2, successCallback);
        
        setTimeout(() => {
          expect(successCallback).toHaveBeenCalledTimes(2);
          expect(successCallback).toHaveBeenNthCalledWith(1, 'result1');
          expect(successCallback).toHaveBeenNthCalledWith(2, 'result2');
          done();
        }, 50);
      }, 50);
    });
  });

  describe('Gestion des erreurs', () => {
    it('devrait afficher "Déjà supprimée." pour une erreur 404', (done) => {
      const error404 = new ApiError('Ressource introuvable.', 404);
      const request = throwError(() => error404);
      
      formAction.run(request, () => {});
      
      setTimeout(() => {
        expect(formAction.error()).toBe('Déjà supprimée.');
        expect(formAction.busy()).toBe(false);
        done();
      }, 50);
    });

    it('devrait afficher le message du backend pour une erreur 409', (done) => {
      const error409 = new ApiError('Restriction déjà existante pour cette période.', 409);
      const request = throwError(() => error409);
      
      formAction.run(request, () => {});
      
      setTimeout(() => {
        expect(formAction.error()).toBe('Restriction déjà existante pour cette période.');
        expect(formAction.busy()).toBe(false);
        done();
      }, 50);
    });

    it('devrait afficher le message par défaut pour d\'autres erreurs', (done) => {
      const error500 = new Error('Erreur serveur');
      const request = throwError(() => error500);
      
      formAction.run(request, () => {});
      
      setTimeout(() => {
        expect(formAction.error()).toBe('Erreur serveur');
        expect(formAction.busy()).toBe(false);
        done();
      }, 50);
    });
  });
});
