import { Component, inject, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { DemoReset } from '../core/demo/demo-reset';
import { demoProfiles, MockSessionProvider, SESSION } from '../core/session/session-provider';
import { Modal } from '../shared/ui/modal';
import { AUTH_MODE } from '../core/config/api-config';
import { KeycloakService } from '../core/auth/keycloak-service';

@Component({
  selector: 'app-account-menu',
  imports: [Modal, RouterLink],
  template: `
    @if (authMode === 'demo') {
      <!-- Mode démo : sélecteur de profils (comportement actuel) -->
      <button #trigger class="button button-secondary" type="button" aria-haspopup="dialog"
        [attr.aria-label]="buttonLabel() + ' · ' + demo.profile().label"
        (click)="picker.value = demo.profile().key; dialog.show(trigger)">
        {{ buttonLabel() }}
      </button>
      <app-modal #dialog label="Compte de démonstration">
        <p class="muted">Profil actif · <strong>{{ demo.profile().label }}</strong></p>
        <form (submit)="$event.preventDefault(); demo.select(picker.value); dialog.close()">
          <label>
            <span>Profil à utiliser</span>
            <select #picker class="field">
              @for (profile of profiles; track profile.key) {
                <option [value]="profile.key">{{ profile.label }}</option>
              }
            </select>
          </label>
          <button class="button" type="submit">Appliquer le profil</button>
        </form>
        <div class="form-buttons demo-actions">
          <a class="button button-secondary" routerLink="/demonstration" (click)="dialog.close()">Scénarios de démonstration</a>
          <button #resetButton class="button button-secondary" type="button" (click)="confirmation.show(resetButton)">
            Réinitialiser la démo
          </button>
        </div>
      </app-modal>
      <app-modal #confirmation label="Réinitialiser la démo" closeLabel="Annuler">
        <p>Les modifications de démonstration de cet onglet seront effacées. SkyCast rouvrira sur Tunis en profil Visiteur.</p>
        <div class="form-buttons demo-actions">
          <button class="button" type="button" (click)="reset.restart()">Confirmer la remise à zéro</button>
        </div>
      </app-modal>
    } @else {
      <!-- Mode Keycloak -->
      @if (session().role === 'visitor') {
        <button class="button" type="button" (click)="keycloak.login()">
          Se connecter
        </button>
      } @else {
        @let currentSession = session();
        <div style="display: flex; gap: 0.5rem; align-items: center;">
          <span class="muted">
            Connecté : <strong>{{ currentSession.role !== 'visitor' ? currentSession.name : 'Utilisateur' }}</strong>
            ({{ currentSession.role === 'admin' ? 'Administrateur' : 'Agriculteur' }})
          </span>
          <button class="button button-secondary" type="button" (click)="keycloak.logout()">
            Se déconnecter
          </button>
        </div>
      }
    }
  `,
  styles: `
    form { display: grid; gap: .85rem; margin-block: 1rem; }
    label { display: grid; gap: .35rem; }
    form button { justify-self: start; }
    .demo-actions { margin-bottom: .85rem; }
  `,
})
export class AccountMenu {
  readonly buttonLabel = input('Compte');
  protected readonly authMode = AUTH_MODE;
  protected readonly session = inject(SESSION).current;
  protected readonly demo = inject(MockSessionProvider);
  protected readonly keycloak = inject(KeycloakService);
  protected readonly profiles = demoProfiles;
  protected readonly reset = inject(DemoReset);
}
