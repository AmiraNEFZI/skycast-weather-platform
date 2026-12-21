import { inject, Injectable } from '@angular/core';
import type { SessionProvider } from '../session/session-provider';
import { KeycloakService } from './keycloak-service';

@Injectable({ providedIn: 'root' })
export class KeycloakSessionProvider implements SessionProvider {
  private readonly keycloak = inject(KeycloakService);
  readonly current = this.keycloak.session;
  readonly changes = this.keycloak.changes;
}
