import { Injectable, signal } from '@angular/core';
import Keycloak from 'keycloak-js';
import { Subject } from 'rxjs';
import type { Session } from '../session/session-provider';
import { KEYCLOAK_CONFIG } from '../config/api-config';
import { sessionFromToken } from './roles';

@Injectable({ providedIn: 'root' })
export class KeycloakService {
  private readonly kc = new Keycloak(KEYCLOAK_CONFIG);
  private readonly sessionSignal = signal<Session>({ role: 'visitor' });
  private readonly transitionsSubject = new Subject<void>();

  readonly session = this.sessionSignal.asReadonly();
  readonly changes = this.transitionsSubject.asObservable();

  async init(): Promise<void> {
    try {
      await this.kc.init({
        onLoad: 'check-sso',
        pkceMethod: 'S256',
        checkLoginIframe: false,
        silentCheckSsoRedirectUri: window.location.origin + '/silent-check-sso.html',
      });
      this.updateSession();

      // Rafraîchir le jeton automatiquement toutes les 30s si connecté
      if (this.kc.authenticated) {
        setInterval(() => {
          this.kc.updateToken(30).then(() => this.updateSession()).catch(() => {
            console.warn('[Keycloak] Rafraîchissement du jeton échoué');
          });
        }, 30_000);
      }
    } catch (error) {
      console.warn('[Keycloak] Initialisation échouée, démarrage en mode Visiteur', error);
      this.updateSession();
    }
  }

  login(): void {
    this.kc.login({ redirectUri: window.location.href });
  }

  logout(): void {
    this.kc.logout({ redirectUri: window.location.origin });
  }

  async freshToken(): Promise<string | null> {
    if (!this.kc.authenticated) return null;
    
    try {
      await this.kc.updateToken(30);
      return this.kc.token || null;
    } catch {
      return null;
    }
  }

  private updateSession(): void {
    const parsed = this.kc.tokenParsed;
    const newSession = sessionFromToken(parsed);
    // Un simple rafraîchissement du jeton ne doit pas recharger les pages ouvertes.
    if (JSON.stringify(newSession) === JSON.stringify(this.sessionSignal())) return;
    this.sessionSignal.set(newSession);
    this.transitionsSubject.next();
  }
}
